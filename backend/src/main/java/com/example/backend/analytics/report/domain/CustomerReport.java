package com.example.backend.analytics.report.domain;

import java.util.List;

public record CustomerReport(ReportPeriod period, List<ContractReport> contracts) {

    public CustomerReport {
        contracts = List.copyOf(contracts);
    }
}
