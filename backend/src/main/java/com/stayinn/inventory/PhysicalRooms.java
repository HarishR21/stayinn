package com.stayinn.inventory;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stayinn.auth.AuthFailure;
import jakarta.validation.constraints.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PhysicalRooms {
    private final JdbcClient db;
    private final NightlyStock stock;

    public record RoomEdit(@NotNull @PositiveOrZero Long version,@NotNull UUID typeId,
        @NotBlank @Size(max=40) @Pattern(regexp="[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*") String number,
        @Size(max=40) String floor,@NotNull Boolean active) {
        public RoomEdit {
            if (number!=null) number=number.strip();
            if (floor!=null) floor=floor.strip();
        }
        @JsonAnySetter public void unknown(String key,Object value) { throw new IllegalArgumentException(); }
    }
    public record ManagedRoom(UUID id,UUID typeId,String number,String floor,boolean active) {}
    public record RoomList(long version,List<ManagedRoom> items) {}

    public List<ManagedRoom> rooms(UUID hotel) {
        return db.sql("""
            select id,type_id,number,floor,active from physical_room
            where hotel_id=? order by lower(number),id
            """).param(hotel).query(ManagedRoom.class).list();
    }

    public UUID save(UUID hotel,UUID existing,String zone,RoomEdit edit) {
        var types=new TreeSet<UUID>();
        types.add(edit.typeId);
        UUID id=existing==null ? UUID.randomUUID() : existing;
        if (existing!=null) {
            var old=db.sql("select id,type_id,number,floor,active from physical_room where hotel_id=? and id=?")
                .params(hotel,id).query(ManagedRoom.class).optional()
                .orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
            types.add(old.typeId);
            stock.lock(hotel,types);
            if (types.size()>1 || old.active && !edit.active || !old.number.equals(edit.number))
                stock.movable(id,zone);
        } else stock.lock(hotel,types);
        if (db.sql("select exists(select from physical_room where hotel_id=? and lower(number)=lower(?) and id<>?)")
            .params(hotel,edit.number,id).query(Boolean.class).single()) throw new AuthFailure(409,"NUMBER_DUPLICATE");
        if (existing==null)
            db.sql("insert into physical_room(id,hotel_id,type_id,number,floor,active) values (?,?,?,?,?,?)")
                .params(id,hotel,edit.typeId,edit.number,edit.floor,edit.active).update();
        else db.sql("update physical_room set type_id=?,number=?,floor=?,active=? where id=?")
            .params(edit.typeId,edit.number,edit.floor,edit.active,id).update();
        stock.refresh(hotel,zone,types);
        return id;
    }
}
