package com.stayinn.hotel;

import com.stayinn.inventory.*;
import com.stayinn.inventory.RoomCatalog.*;
import com.stayinn.inventory.PhysicalRooms.*;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class InventoryManagement {
    private final JdbcClient db;
    private final HotelSubmission submissions;
    private final RoomCatalog catalog;
    private final PhysicalRooms rooms;
    private final HotelCatalog amenities;
    private final PropertyImages images;
    private final TransactionTemplate tx;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;

    public record Property(UUID id,String name,String zone,String status,long version) {}
    record Revision(List<ManagedType> types,List<ManagedRoom> rooms) {}

    public Property property(UUID actor,UUID id,Long version) {
        return property(actor,id,version,version!=null);
    }

    public Property property(UUID actor,UUID id,Long version,boolean lock) {
        if (lock) submissions.lockPartner(actor);
        var row=db.sql("""
            select id,name,zone,status,version from hotel where id=? and owner_id=?
            """+(lock ? " for update" : "")).params(id,actor)
            .query(Property.class).optional().orElseThrow(CatalogRules::missing);
        if (!Set.of("APPROVED","SUSPENDED").contains(row.status) || version!=null && version!=row.version)
            throw HotelSubmission.stale();
        return row;
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public TypeList types(UUID actor,UUID hotel) {
        var row=property(actor,hotel,null);
        return new TypeList(row.name,row.version,catalog.types(hotel));
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public RoomList rooms(UUID actor,UUID hotel) {
        return new RoomList(property(actor,hotel,null).version,rooms.rooms(hotel));
    }

    public void type(UUID actor,UUID hotel,UUID existing,TypeEdit edit,List<MultipartFile> files) {
        UUID id=existing==null ? hotel : db.sql("select hotel_id from room_type where id=?")
            .param(existing).query(UUID.class).optional().orElseThrow(CatalogRules::missing);
        property(actor,id,null);
        if (files.size()>edit.images().size()) throw CatalogRules.invalid();
        var staged=images.stage(files);
        tx.executeWithoutResult(transaction->{
            var row=property(actor,id,edit.version());
            UUID type=catalog.saveType(id,existing,row.zone,edit);
            amenities.updateTypeAmenities(type,edit.amenities());
            images.updateType(id,type,edit.images(),staged);
            record(actor,row,type,existing==null ? "TYPE_ADDED" : "TYPE_EDITED");
        });
    }

    @Transactional
    public void room(UUID actor,UUID hotel,UUID existing,RoomEdit edit) {
        UUID id=existing==null ? hotel : db.sql("select hotel_id from physical_room where id=?")
            .param(existing).query(UUID.class).optional().orElseThrow(CatalogRules::missing);
        var row=property(actor,id,edit.version());
        UUID room=rooms.save(id,existing,row.zone,edit);
        record(actor,row,room,existing==null ? "ROOM_ADDED" : "ROOM_EDITED");
    }

    private void record(UUID actor,Property row,UUID target,String action) {
        var revision=new Revision(catalog.types(row.id),rooms.rooms(row.id));
        var numbers=revision.rooms.stream().filter(ManagedRoom::active).collect(Collectors.groupingBy(
            ManagedRoom::typeId,Collectors.mapping(r->new Listing.RoomNumber(r.number(),r.floor()),Collectors.toList())));
        // Keep every gallery in the listing so later hotel-only edits retain room photos.
        var types=revision.types.stream().map(t->new Listing.UnitType(t.name(),t.description(),t.price(),
            t.occupancy(),t.adults(),t.children(),t.amenities(),t.images(),numbers.getOrDefault(t.id(),List.of()))).toList();
        db.sql("update hotel set version=version+1,profile=jsonb_set(profile,'{types}',cast(? as jsonb)) where id=?")
            .params(json.writeValueAsString(types),row.id).update();
        events.publishEvent(new HotelSubmission.Change(row.id,actor,row.status,"INVENTORY_EDITED",null));
        db.sql("insert into inventory_history values (?,?,?,?,cast(? as jsonb))")
            .params(row.id,row.version+1,target,action,json.writeValueAsString(revision)).update();
    }
}
