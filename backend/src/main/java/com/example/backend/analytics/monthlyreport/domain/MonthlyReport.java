package com.example.backend.analytics.monthlyreport.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.util.List;

public record MonthlyReport(CustomerCompanyId company, SendDay sendDay, List<Participant> recipients) {

    public MonthlyReport {
        recipients = List.copyOf(recipients);
    }
}
