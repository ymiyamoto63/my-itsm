package com.example.backend.servicedesk.recurringwork.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.recurringwork.application.RecurringWorkBook;
import com.example.backend.servicedesk.recurringwork.application.RecurringWorks;
import com.example.backend.servicedesk.recurringwork.domain.Frequency;
import com.example.backend.servicedesk.recurringwork.domain.HolidayPolicy;
import com.example.backend.servicedesk.recurringwork.domain.Recurrence;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWork;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkDraft;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkId;
import com.example.backend.servicedesk.request.domain.Priority;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RecurringWorkController {

    record ReporterResponse(UUID id, String displayName) {}

    record RecurringWorkResponse(
            UUID id,
            UUID requestTypeId,
            String summary,
            String details,
            ReporterResponse reporter,
            Priority priority,
            Frequency frequency,
            @Nullable DayOfWeek weekday,
            @Nullable Integer monthDay,
            int intervalMonths,
            LocalTime time,
            LocalDate startsOn,
            @Nullable LocalDate endsOn,
            HolidayPolicy holidayPolicy,
            boolean enabled,
            @Nullable Instant nextRunAt) {

        static RecurringWorkResponse of(RecurringWorks.Scheduled scheduled) {
            RecurringWork work = scheduled.work();
            Recurrence recurrence = work.recurrence();
            return new RecurringWorkResponse(
                    work.id().value(),
                    work.requestType().value(),
                    work.summary(),
                    work.details(),
                    new ReporterResponse(work.reporter().value(), scheduled.reporterName()),
                    work.priority(),
                    recurrence.frequency(),
                    recurrence.weekday(),
                    recurrence.monthDay(),
                    recurrence.intervalMonths(),
                    recurrence.time(),
                    recurrence.startsOn(),
                    recurrence.endsOn(),
                    recurrence.holidays(),
                    work.enabled(),
                    scheduled.nextRunAt());
        }
    }

    record RecurringWorkBody(
            @NotNull UUID requestTypeId,
            @NotNull String summary,
            @NotNull String details,
            @NotNull UUID reporterId,
            @NotNull Priority priority,
            @NotNull Frequency frequency,
            @Nullable DayOfWeek weekday,
            @Nullable Integer monthDay,
            @NotNull Integer intervalMonths,
            @NotNull LocalTime time,
            @NotNull LocalDate startsOn,
            @Nullable LocalDate endsOn,
            @NotNull HolidayPolicy holidayPolicy,
            @NotNull Boolean enabled) {

        RecurringWorkDraft draft() {
            return new RecurringWorkDraft(
                    new RequestTypeId(requestTypeId),
                    summary,
                    details,
                    new UserId(reporterId),
                    priority,
                    new Recurrence(frequency, weekday, monthDay, intervalMonths, time, startsOn, endsOn, holidayPolicy),
                    enabled);
        }
    }

    private final RecurringWorkBook book;

    RecurringWorkController(RecurringWorkBook book) {
        this.book = book;
    }

    @GetMapping("/api/services/{key}/recurring-works")
    List<RecurringWorkResponse> list(@PathVariable String key) {
        return book.list(new ItServiceKey(key)).stream()
                .map(RecurringWorkResponse::of)
                .toList();
    }

    @PostMapping("/api/services/{key}/recurring-works")
    @ResponseStatus(HttpStatus.CREATED)
    RecurringWorkResponse add(
            @PathVariable String key,
            @Valid @RequestBody RecurringWorkBody body,
            @AuthenticationPrincipal SignedInUser signedIn) {
        return RecurringWorkResponse.of(book.add(signedIn.user(), new ItServiceKey(key), body.draft()));
    }

    @PutMapping("/api/services/{key}/recurring-works/{id}")
    RecurringWorkResponse change(
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody RecurringWorkBody body,
            @AuthenticationPrincipal SignedInUser signedIn) {
        return RecurringWorkResponse.of(
                book.change(signedIn.user(), new ItServiceKey(key), new RecurringWorkId(id), body.draft()));
    }

    @DeleteMapping("/api/services/{key}/recurring-works/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable String key, @PathVariable UUID id, @AuthenticationPrincipal SignedInUser signedIn) {
        book.remove(signedIn.user(), new ItServiceKey(key), new RecurringWorkId(id));
    }
}
