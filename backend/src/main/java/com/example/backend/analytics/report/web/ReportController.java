package com.example.backend.analytics.report.web;

import com.example.backend.analytics.report.application.CustomerReports;
import com.example.backend.analytics.report.application.ItServiceReports;
import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.analytics.report.domain.ReportRange;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReportController {

    private final ItServiceReports reports;
    private final CustomerReports customerReports;

    ReportController(ItServiceReports reports, CustomerReports customerReports) {
        this.reports = reports;
        this.customerReports = customerReports;
    }

    @GetMapping("/api/services/{key}/report")
    ReportResponse report(
            @PathVariable String key,
            @RequestParam(required = false) @Nullable Integer days,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to) {
        return ReportResponse.of(reports.report(new ItServiceKey(key), ReportRange.of(days, from, to)));
    }

    @GetMapping("/api/customer-companies/{id}/report")
    CustomerReportResponse customerReport(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to) {
        return CustomerReportResponse.of(
                customerReports.report(new CustomerCompanyId(id), new ReportPeriod(from, to), signedIn.user()));
    }

    @GetMapping("/api/customer-reports/mine")
    CustomerReportResponse myReport(
            @AuthenticationPrincipal SignedInUser signedIn, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return CustomerReportResponse.of(customerReports.mine(new ReportPeriod(from, to), signedIn.user()));
    }
}
