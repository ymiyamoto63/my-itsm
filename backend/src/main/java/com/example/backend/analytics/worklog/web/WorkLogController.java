package com.example.backend.analytics.worklog.web;

import com.example.backend.analytics.report.domain.ReportPeriod;
import com.example.backend.analytics.worklog.application.WorkLogBook;
import com.example.backend.analytics.worklog.domain.WorkLog;
import com.example.backend.analytics.worklog.domain.WorkLogDraft;
import com.example.backend.analytics.worklog.domain.WorkLogId;
import com.example.backend.analytics.worklog.domain.WorkReport;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WorkLogController {

    record LogBody(
            @NotNull Integer minutes,
            @NotNull LocalDate workedOn,
            @NotNull String note) {

        WorkLogDraft toDraft() {
            return new WorkLogDraft(minutes, workedOn, note);
        }
    }

    record Person(UUID id, String displayName) {}

    record LogResponse(UUID id, Person author, int minutes, LocalDate workedOn, String note, boolean changeable) {

        static LogResponse of(WorkLog log, SignedInUser viewer) {
            return new LogResponse(
                    log.id().value(),
                    new Person(log.author().id().value(), log.author().displayName()),
                    log.draft().minutes(),
                    log.draft().workedOn(),
                    log.draft().note(),
                    log.canBeChangedBy(viewer.user()));
        }
    }

    record RequestLogsResponse(int totalMinutes, List<LogResponse> entries) {}

    record PersonTotalResponse(Person person, int minutes, int entries) {}

    record RequestTotalResponse(String key, String summary, int minutes) {}

    record ReportResponse(int totalMinutes, List<PersonTotalResponse> people, List<RequestTotalResponse> requests) {

        static ReportResponse of(WorkReport report) {
            return new ReportResponse(
                    report.totalMinutes(),
                    report.people().stream()
                            .map(total -> new PersonTotalResponse(
                                    new Person(
                                            total.person().id().value(),
                                            total.person().displayName()),
                                    total.minutes(),
                                    total.entries()))
                            .toList(),
                    report.requests().stream()
                            .map(total ->
                                    new RequestTotalResponse(total.key().value(), total.summary(), total.minutes()))
                            .toList());
        }
    }

    private final WorkLogBook book;

    WorkLogController(WorkLogBook book) {
        this.book = book;
    }

    @GetMapping("/api/requests/{key}/work-logs")
    RequestLogsResponse list(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        List<WorkLog> logs = book.forRequest(RequestKey.parse(key));
        return new RequestLogsResponse(
                logs.stream().mapToInt(log -> log.draft().minutes()).sum(),
                logs.stream().map(log -> LogResponse.of(log, signedIn)).toList());
    }

    @PostMapping("/api/requests/{key}/work-logs")
    @ResponseStatus(HttpStatus.CREATED)
    LogResponse log(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody LogBody body) {
        return LogResponse.of(book.log(signedIn.user(), RequestKey.parse(key), body.toDraft()), signedIn);
    }

    @PutMapping("/api/work-logs/{id}")
    LogResponse change(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody LogBody body) {
        return LogResponse.of(book.change(signedIn.user(), new WorkLogId(id), body.toDraft()), signedIn);
    }

    @DeleteMapping("/api/work-logs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        book.delete(signedIn.user(), new WorkLogId(id));
    }

    @GetMapping("/api/support-desks/{key}/work-report")
    ReportResponse report(@PathVariable String key, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return ReportResponse.of(book.report(new SupportDeskKey(key), new ReportPeriod(from, to)));
    }
}
