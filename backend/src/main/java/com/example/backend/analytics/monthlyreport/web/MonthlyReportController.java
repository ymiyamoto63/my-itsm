package com.example.backend.analytics.monthlyreport.web;

import com.example.backend.analytics.monthlyreport.application.MonthlyReportAdministration;
import com.example.backend.analytics.monthlyreport.domain.MonthlyReport;
import com.example.backend.analytics.monthlyreport.domain.SendDay;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customer-companies/{id}/monthly-report")
class MonthlyReportController {

    record RecipientResponse(UUID id, String displayName) {

        static RecipientResponse of(Participant participant) {
            return new RecipientResponse(participant.id().value(), participant.displayName());
        }
    }

    record ScheduleResponse(int sendDay, List<RecipientResponse> recipients) {

        static ScheduleResponse of(MonthlyReport report) {
            return new ScheduleResponse(
                    report.sendDay().value(),
                    report.recipients().stream().map(RecipientResponse::of).toList());
        }
    }

    record SettingResponse(@Nullable ScheduleResponse schedule, List<RecipientResponse> candidates) {}

    record ScheduleBody(@NotNull Integer sendDay, @NotNull List<@NotNull UUID> recipientIds) {}

    private final MonthlyReportAdministration administration;

    MonthlyReportController(MonthlyReportAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    SettingResponse get(@PathVariable UUID id) {
        MonthlyReportAdministration.Setting setting = administration.get(new CustomerCompanyId(id));
        return new SettingResponse(
                setting.report().map(ScheduleResponse::of).orElse(null),
                setting.candidates().stream().map(RecipientResponse::of).toList());
    }

    @PutMapping
    ScheduleResponse set(
            @PathVariable UUID id,
            @Valid @RequestBody ScheduleBody body,
            @AuthenticationPrincipal SignedInUser signedIn) {
        return ScheduleResponse.of(administration.set(
                new CustomerCompanyId(id),
                new SendDay(body.sendDay()),
                body.recipientIds().stream().map(UserId::new).collect(Collectors.toSet()),
                signedIn.user()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void stop(@PathVariable UUID id, @AuthenticationPrincipal SignedInUser signedIn) {
        administration.stop(new CustomerCompanyId(id), signedIn.user());
    }
}
