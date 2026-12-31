package com.stayinn.inventory;

import com.stayinn.jobs.Work;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryPreparation {
    private final JdbcClient db;
    private final NightlyStock stock;
    private final TransactionTemplate tx;

    private record Hotel(UUID id,String zone,LocalDate inventoryPreparedOn) {}

    public void daily() { prepare(false); }

    public void prepare(boolean catchUp) { prepare(catchUp,new Work()); }

    public void prepare(boolean catchUp,Work work) {
        var hotels=db.sql("select id,zone,inventory_prepared_on from hotel order by id").query(Hotel.class).list();
        for (var hotel:hotels) {
            if (!catchUp && stock.today(hotel.zone).equals(hotel.inventoryPreparedOn)) { work.skipped(); continue; }
            try {
                boolean prepared=Boolean.TRUE.equals(tx.execute(status->{
                    var current=db.sql("select id,zone,inventory_prepared_on from hotel where id=? for update")
                        .param(hotel.id).query(Hotel.class).optional();
                    if (current.isEmpty()) return false;
                    LocalDate date=stock.today(current.get().zone);
                    if (!catchUp && date.equals(current.get().inventoryPreparedOn)) return false;
                    var types=db.sql("select id from room_type where hotel_id=? order by id")
                        .param(hotel.id).query(UUID.class).list();
                    if (!types.isEmpty()) stock.lock(hotel.id,types);
                    stock.ensureHorizon(hotel.id,date);
                    db.sql("update hotel set inventory_prepared_on=? where id=?").params(date,hotel.id).update();
                    return true;
                }));
                if(prepared) work.processed(); else work.skipped();
            } catch (RuntimeException failure) {
                work.failed();
                log.warn("Inventory preparation failed for hotel {}",hotel.id);
            }
        }
    }
}
