package com.example.backend.analytics.report.web;

import com.example.backend.analytics.report.domain.ContractReport;
import com.example.backend.analytics.report.domain.CustomerReport;
import com.example.backend.analytics.report.domain.ItServiceReport;
import com.example.backend.platform.organization.domain.CustomerScope;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

record CustomerReportResponse(LocalDate from, LocalDate to, List<ContractItem> contracts) {

    record Party(CustomerScope.Kind kind, UUID id, String name) {}

    record ContractItem(
            UUID id,
            String serviceName,
            Party party,
            String planName,
            int created,
            int resolved,
            List<ItServiceReport.SlaResult> sla,
            List<Integer> ratings) {}

    static CustomerReportResponse of(CustomerReport report) {
        return new CustomerReportResponse(
                report.period().first(),
                report.period().last(),
                report.contracts().stream().map(CustomerReportResponse::item).toList());
    }

    private static ContractItem item(ContractReport report) {
        CustomerScope party = report.party();
        return new ContractItem(
                report.contract().value(),
                report.serviceName(),
                new Party(party.kind(), party.id(), party.name()),
                report.planName(),
                report.created(),
                report.resolved(),
                report.sla(),
                report.ratings());
    }
}
