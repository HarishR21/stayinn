package com.stayinn.reporting;

import com.stayinn.auth.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/reports",produces="application/json")
@RequiredArgsConstructor
@Tag(name="Reports",description="Active Admin only. Use hotel-local dates, start inclusive and end exclusive. Optional cityId and hotelId must agree. Decimal INR amounts and percentage metrics are strings. Null ratios mean N/A. Problem Details for invalid filters (400), missing session (401), forbidden role (403) and unknown IDs (404).")
public class ReportController {
    private final Reports reports;
    private final AccountService accounts;

    @GetMapping("/summary")
    @Operation(summary="API-RPT-01 Weighted totals and hotel filter options",
        description="Set includeDetails=true to include the three breakdowns from the same database snapshot.")
    public Reports.ReportSummary reportSummary(@RequestParam LocalDate start,@RequestParam LocalDate end,
        @RequestParam(required=false) UUID cityId,@RequestParam(required=false) UUID hotelId,
        @RequestParam(defaultValue="false") boolean includeDetails,HttpSession session,Authentication auth) {
        accounts.admin(auth,session);
        return reports.summary(reports.scope(start,end,cityId,hotelId),includeDetails);
    }

    @GetMapping("/hotel-days")
    @Operation(summary="API-RPT-02 Daily historical capacity, occupancy, ADR and RevPAR by hotel")
    public List<Operations.HotelDay> hotelDays(@RequestParam LocalDate start,@RequestParam LocalDate end,
        @RequestParam(required=false) UUID cityId,@RequestParam(required=false) UUID hotelId,
        HttpSession session,Authentication auth) {
        accounts.admin(auth,session);
        return reports.days(reports.scope(start,end,cityId,hotelId));
    }

    @GetMapping("/arrivals")
    @Operation(summary="API-RPT-03 Cancellations and no-shows by final scheduled arrival with denominators")
    public List<Operations.ArrivalDay> reportArrivals(@RequestParam LocalDate start,@RequestParam LocalDate end,
        @RequestParam(required=false) UUID cityId,@RequestParam(required=false) UUID hotelId,
        HttpSession session,Authentication auth) {
        accounts.admin(auth,session);
        return reports.arrivals(reports.scope(start,end,cityId,hotelId));
    }

    @GetMapping("/cities")
    @Operation(summary="API-RPT-04 City revenue, retained charges, GST, refund obligations, receivables and payouts")
    public List<CityAccounts.CityRevenue> cityRevenue(@RequestParam LocalDate start,@RequestParam LocalDate end,
        @RequestParam(required=false) UUID cityId,@RequestParam(required=false) UUID hotelId,
        HttpSession session,Authentication auth) {
        accounts.admin(auth,session);
        return reports.cities(reports.scope(start,end,cityId,hotelId));
    }
}
