package com.example.backend.analytics.report.web;

import com.example.backend.analytics.report.application.ItServiceReports;
import com.example.backend.analytics.report.domain.ReportRange;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReportController {

    private final ItServiceReports reports;

    ReportController(ItServiceReports reports) {
        this.reports = reports;
    }

    @GetMapping("/api/services/{key}/report")
    ReportResponse report(
            @PathVariable String key,
            @RequestParam(required = false) @Nullable Integer days,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to) {
        return ReportResponse.of(reports.report(new ItServiceKey(key), ReportRange.of(days, from, to)));
    }
}
