package com.example.backend.analytics.monthlyreport.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record MonthlyReportChanged(User actor, String company, List<SettingChange> changes) {

    public MonthlyReportChanged {
        changes = List.copyOf(changes);
    }
}
