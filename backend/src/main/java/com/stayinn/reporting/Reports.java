package com.stayinn.reporting;

import com.stayinn.auth.AuthFailure;
import com.stayinn.reporting.Operations.*;
import com.stayinn.reporting.CityAccounts.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class Reports {
    private final Operations operations;
    private final CityAccounts accounts;
    private final JdbcClient db;
    private final Clock clock;

    public record ReportHotel(UUID id,String name,UUID cityId,String city,String state) {}
    public record ReportDetails(List<HotelDay> hotelDays,List<ArrivalDay> arrivals,List<CityRevenue> cities) {}
    public record ReportSummary(Instant asOf,Performance metrics,ArrivalRates rates,Financials amounts,
                                List<ReportHotel> hotels,ReportDetails details) {}

    ReportScope scope(LocalDate start,LocalDate end,UUID city,UUID hotel) {
        return new ReportScope(start,end,city,hotel,clock.instant());
    }

    private void validate(ReportScope scope) {
        if(scope.cityId()!=null && !db.sql("select exists(select from city where id=?)")
                .param(scope.cityId()).query(Boolean.class).single()) throw new AuthFailure(404,"RESOURCE_NOT_FOUND");
        if(scope.hotelId()!=null) {
            var city=db.sql("select city_id from hotel where id=?").param(scope.hotelId()).query(UUID.class)
                .optional().orElseThrow(()->new AuthFailure(404,"RESOURCE_NOT_FOUND"));
            if(scope.cityId()!=null && !city.equals(scope.cityId())) throw new AuthFailure(400,"VALIDATION_FAILED");
        }
    }

    public ReportSummary summary(ReportScope scope,boolean includeDetails) {
        validate(scope);
        var days=operations.days(scope);
        var arrivals=operations.arrivals(scope);
        var cities=accounts.cities(scope);
        var hotels=db.sql("""
            select h.id,h.name,h.city_id,c.name city,c.state from hotel h join city c on c.id=h.city_id
            order by c.name,c.state,h.name,h.id
            """).query(ReportHotel.class).list();
        return new ReportSummary(scope.now(),Operations.combined(days),Operations.combinedArrivals(arrivals),
            CityAccounts.combined(cities),hotels,includeDetails?new ReportDetails(days,arrivals,cities):null);
    }

    public List<HotelDay> days(ReportScope scope) {
        validate(scope);
        return operations.days(scope);
    }

    public List<ArrivalDay> arrivals(ReportScope scope) {
        validate(scope);
        return operations.arrivals(scope);
    }

    public List<CityRevenue> cities(ReportScope scope) {
        validate(scope);
        return accounts.cities(scope);
    }
}
