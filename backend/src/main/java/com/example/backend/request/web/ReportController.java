package com.example.backend.request.web;

import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.application.ProjectReports;
import com.example.backend.request.domain.ReportPeriod;
import java.time.LocalDate;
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
    ReportResponse report(@PathVariable String key, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return ReportResponse.of(reports.report(new ProjectKey(key), new ReportPeriod(from, to)));
    }
}
