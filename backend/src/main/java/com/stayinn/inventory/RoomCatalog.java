package com.stayinn.inventory;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.stayinn.auth.AuthFailure;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RoomCatalog {
    private final JdbcClient db;
    private final NightlyStock stock;

    public record TypeEdit(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=120) String name,
        @NotBlank @Size(max=3000) String description,
        @NotNull @Pattern(regexp="[0-9]{1,13}([.][0-9]{1,2})?") String price,
        @NotNull @Positive Integer occupancy,@NotNull @PositiveOrZero Integer adults,
        @NotNull @PositiveOrZero Integer children,@NotNull Boolean active,
        @NotNull List<@NotNull UUID> amenities,@NotNull @Size(max=5) List<@NotBlank String> images) {
        public TypeEdit {
            if (name!=null) name=name.replaceAll("(?U)\\s+"," ").strip();
        }
        @JsonAnySetter public void unknown(String key,Object value) { throw new IllegalArgumentException(); }
    }
    public record ManagedType(UUID id,String name,String description,String price,int occupancy,int adults,
                              int children,boolean active,int count,List<UUID> amenities,List<String> images) {}
    public record TypeList(String hotelName,long version,List<ManagedType> items) {}

    public List<ManagedType> types(UUID hotel) {
        return db.sql("""
            select t.*,(select count(*) from physical_room r where r.type_id=t.id and r.active) rooms,
                array(select amenity_id from room_type_amenity where type_id=t.id order by amenity_id) amenities,
                array(select id::text from property_image where type_id=t.id order by position) images
            from room_type t where hotel_id=? order by lower(name),id
            """).param(hotel).query((rs,n)->new ManagedType(rs.getObject("id",UUID.class),rs.getString("name"),
                rs.getString("description"),rs.getBigDecimal("base_price").toPlainString(),rs.getInt("max_occupancy"),
                rs.getInt("max_adults"),rs.getInt("max_children"),rs.getBoolean("active"),rs.getInt("rooms"),
                Arrays.asList((UUID[])rs.getArray("amenities").getArray()),
                Arrays.asList((String[])rs.getArray("images").getArray()))).list();
    }

    public UUID saveType(UUID hotel,UUID existing,String zone,TypeEdit edit) {
        var price=new BigDecimal(edit.price);
        if (edit.adults>edit.occupancy || edit.children>edit.occupancy || (edit.adults==0 && edit.children==0)
            || price.signum()<=0) throw new AuthFailure(400,"ROOM_LIMITS");
        UUID id=existing==null ? UUID.randomUUID() : existing;
        if (existing!=null) stock.lock(hotel,List.of(id));
        if (db.sql("select exists(select from room_type where hotel_id=? and lower(name)=lower(?) and id<>?)")
            .params(hotel,edit.name,id).query(Boolean.class).single()) throw new AuthFailure(409,"TYPE_DUPLICATE");
        if (existing==null)
            db.sql("""
                insert into room_type(id,hotel_id,name,description,base_price,max_occupancy,max_adults,max_children,active)
                values (?,?,?,?,?,?,?,?,?)
                """).params(id,hotel,edit.name,edit.description.strip(),price,edit.occupancy,edit.adults,edit.children,edit.active).update();
        else db.sql("""
            update room_type set name=?,description=?,base_price=?,max_occupancy=?,max_adults=?,max_children=?,active=?
            where id=?
            """).params(edit.name,edit.description.strip(),price,edit.occupancy,edit.adults,edit.children,edit.active,id).update();
        stock.refresh(hotel,zone,List.of(id));
        return id;
    }
}
