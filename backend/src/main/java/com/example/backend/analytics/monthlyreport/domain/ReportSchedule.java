package com.example.backend.analytics.monthlyreport.domain;

import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;

public record ReportSchedule(CustomerCompanyId company, String companyName, SendDay sendDay, YearMonth sentThrough) {

    public Optional<YearMonth> dueOn(LocalDate today) {
        YearMonth due = sendDay.lastMonthDueOn(today);
        return due.isAfter(sentThrough) ? Optional.of(due) : Optional.empty();
    }
}
