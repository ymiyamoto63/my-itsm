package com.example.backend.csvexport.web;

import com.example.backend.csvexport.application.QueueExport;
import com.example.backend.csvexport.application.ReportExport;
import com.example.backend.identity.application.SignedInUser;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.report.domain.ReportPeriod;
import com.example.backend.request.domain.QueueQuery;
import com.example.backend.shared.domain.InvalidInputException;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CsvExportController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final QueueExport queue;
    private final ReportExport reports;

    CsvExportController(QueueExport queue, ReportExport reports) {
        this.queue = queue;
        this.reports = reports;
    }

    @GetMapping("/api/queue/export")
    ResponseEntity<String> queue(
            @AuthenticationPrincipal SignedInUser signedIn,
            QueueQuery query,
            @RequestParam(defaultValue = "UTC") String zone) {
        return csv(
                "queue.csv",
                queue.queue(signedIn.user(), query.toFilter(), zoneOf(zone)).render());
    }

    @GetMapping("/api/projects/{key}/report/export")
    ResponseEntity<String> report(
            @PathVariable String key,
            @RequestParam(required = false) @Nullable Integer days,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to) {
        ProjectKey project = new ProjectKey(key);
        String filename = "report-" + project.value() + ".csv";
        if (days != null) {
            return csv(filename, reports.recent(project, days).render());
        }
        if (from == null || to == null) {
            throw new InvalidInputException("a report needs days, or from and to");
        }
        return csv(filename, reports.report(project, new ReportPeriod(from, to)).render());
    }

    private static ResponseEntity<String> csv(String filename, String body) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(filename)
                                .build()
                                .toString())
                .body(body);
    }

    private static ZoneId zoneOf(String zone) {
        try {
            return ZoneId.of(zone);
        } catch (DateTimeException e) {
            throw new InvalidInputException("unknown time zone " + zone);
        }
    }
}
