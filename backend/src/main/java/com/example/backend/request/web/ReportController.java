package com.example.backend.request.web;

import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.application.ProjectReports;
import com.example.backend.request.domain.ReportPeriod;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReportController {

    private final ProjectReports reports;

    ReportController(ProjectReports reports) {
        this.reports = reports;
    }

    @GetMapping("/api/projects/{key}/report")
    ReportResponse report(
            @PathVariable String key,
            @RequestParam(required = false) @Nullable Integer days,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to) {
        ProjectKey project = new ProjectKey(key);
        if (days != null) {
            return ReportResponse.of(reports.recent(project, days));
        }
        if (from == null || to == null) {
            throw new InvalidInputException("a report needs days, or from and to");
        }
        return ReportResponse.of(reports.report(project, new ReportPeriod(from, to)));
    }
}
