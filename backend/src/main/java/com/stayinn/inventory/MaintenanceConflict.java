package com.stayinn.inventory;

import com.stayinn.auth.AuthFailure;
import java.time.LocalDate;
import java.util.List;

public final class MaintenanceConflict extends AuthFailure {
    public final List<LocalDate> dates;
    public final List<String> references;

    MaintenanceConflict(String code,List<LocalDate> dates,List<String> references) {
        super(409,code);
        this.dates=dates;
        this.references=references;
    }
}
