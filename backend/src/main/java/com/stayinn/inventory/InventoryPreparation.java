package com.stayinn.inventory;

import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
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

    @EventListener(ApplicationReadyEvent.class)
    public void startup() { prepare(true); }

    // Check for a local date change. Each hotel advances once per local day.
    @Scheduled(cron="${stayinn.inventory.cron:0 * * * * *}",zone="UTC")
    public void daily() { prepare(false); }

    public void prepare(boolean catchUp) {
        var hotels=db.sql("select id,zone,inventory_prepared_on from hotel order by id").query(Hotel.class).list();
        for (var hotel:hotels) {
            if (!catchUp && stock.today(hotel.zone).equals(hotel.inventoryPreparedOn)) continue;
            try {
                tx.executeWithoutResult(status->{
                    var current=db.sql("select id,zone,inventory_prepared_on from hotel where id=? for update")
                        .param(hotel.id).query(Hotel.class).optional();
                    if (current.isEmpty()) return;
                    LocalDate date=stock.today(current.get().zone);
                    if (!catchUp && date.equals(current.get().inventoryPreparedOn)) return;
                    var types=db.sql("select id from room_type where hotel_id=? order by id")
                        .param(hotel.id).query(UUID.class).list();
                    if (!types.isEmpty()) stock.lock(hotel.id,types);
                    stock.ensureHorizon(hotel.id,date);
                    db.sql("update hotel set inventory_prepared_on=? where id=?").params(date,hotel.id).update();
                });
            } catch (RuntimeException failure) {
                log.error("Inventory preparation failed for hotel {}",hotel.id,failure);
            }
        }
    }
}
