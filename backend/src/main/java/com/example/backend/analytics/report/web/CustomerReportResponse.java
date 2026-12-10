package com.example.backend.analytics.report.web;

import com.example.backend.analytics.report.domain.Availability;
import com.example.backend.analytics.report.domain.ContractReport;
import com.example.backend.analytics.report.domain.CustomerReport;
import com.example.backend.analytics.report.domain.ItServiceReport;
import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import com.example.backend.platform.organization.domain.CustomerScope;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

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
            List<Integer> ratings,
            @Nullable AvailabilityItem availability) {}

    record AvailabilityItem(
            BigDecimal percent,
            long downtimeMinutes,
            @Nullable BigDecimal target,
            @Nullable Boolean met) {

        static @Nullable AvailabilityItem of(@Nullable Availability availability) {
            if (availability == null) {
                return null;
            }
            AvailabilityTarget target = availability.target();
            return new AvailabilityItem(
                    availability.percent(),
                    availability.downMinutes(),
                    target == null ? null : target.percent(),
                    availability.met());
        }
    }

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
                report.ratings(),
                AvailabilityItem.of(report.availability()));
    }
}
