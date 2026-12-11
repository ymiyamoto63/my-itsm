package com.example.backend.servicedesk.retention.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.retention.application.LegalHoldRoster;
import com.example.backend.servicedesk.retention.application.RetentionSettings;
import com.example.backend.servicedesk.retention.application.RetentionView;
import com.example.backend.servicedesk.retention.domain.HeldTarget;
import com.example.backend.servicedesk.retention.domain.LegalHold;
import com.example.backend.servicedesk.retention.domain.LegalHoldId;
import com.example.backend.servicedesk.retention.domain.PurgeCounts;
import com.example.backend.servicedesk.retention.domain.RetentionPolicy;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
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
class RetentionController {

    record PolicyBody(
            @NotNull Integer requestYears,
            @NotNull Integer attachmentYears,
            @NotNull Integer serviceFileDays,
            @NotNull Integer endedCompanyDays) {

        RetentionPolicy policy() {
            return new RetentionPolicy(requestYears, attachmentYears, serviceFileDays, endedCompanyDays);
        }
    }

    record RetentionResponse(@Nullable RetentionPolicy policy, PurgeCounts due) {

        static RetentionResponse of(RetentionView view) {
            return new RetentionResponse(view.policy(), view.due());
        }
    }

    record HoldBody(@Nullable UUID companyId, @Nullable String requestKey) {}

    record HeldCompany(UUID id, String name) {}

    record HeldRequest(String key, String summary) {}

    record HoldResponse(
            UUID id,
            @Nullable HeldCompany company,
            @Nullable HeldRequest request,
            String placedBy,
            Instant placedAt) {

        static HoldResponse of(LegalHold hold) {
            return switch (hold.target()) {
                case HeldTarget.Company company ->
                    new HoldResponse(
                            hold.id().value(),
                            new HeldCompany(company.id().value(), company.name()),
                            null,
                            hold.placedBy(),
                            hold.placedAt());
                case HeldTarget.Request request ->
                    new HoldResponse(
                            hold.id().value(),
                            null,
                            new HeldRequest(request.key().value(), request.summary()),
                            hold.placedBy(),
                            hold.placedAt());
            };
        }
    }

    private final RetentionSettings settings;
    private final LegalHoldRoster holds;

    RetentionController(RetentionSettings settings, LegalHoldRoster holds) {
        this.settings = settings;
        this.holds = holds;
    }

    @GetMapping("/api/settings/retention")
    RetentionResponse view() {
        return RetentionResponse.of(settings.view());
    }

    @PostMapping("/api/settings/retention/preview")
    PurgeCounts preview(@Valid @RequestBody PolicyBody body) {
        return settings.preview(body.policy());
    }

    @PutMapping("/api/settings/retention")
    RetentionResponse set(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody PolicyBody body) {
        settings.set(body.policy(), signedIn.user());
        return RetentionResponse.of(settings.view());
    }

    @DeleteMapping("/api/settings/retention")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void stop(@AuthenticationPrincipal SignedInUser signedIn) {
        settings.set(null, signedIn.user());
    }

    @GetMapping("/api/legal-holds")
    List<HoldResponse> holds() {
        return list();
    }

    @PostMapping("/api/legal-holds")
    List<HoldResponse> place(@AuthenticationPrincipal SignedInUser signedIn, @RequestBody HoldBody body) {
        UUID company = body.companyId();
        String request = body.requestKey();
        if ((company == null) == (request == null)) {
            throw new InvalidInputException("give either a customer company or a request");
        }
        if (company != null) {
            holds.holdCompany(new CustomerCompanyId(company), signedIn.user());
        } else {
            holds.holdRequest(RequestKey.parse(request), signedIn.user());
        }
        return list();
    }

    @DeleteMapping("/api/legal-holds/{id}")
    List<HoldResponse> lift(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        holds.lift(new LegalHoldId(id), signedIn.user());
        return list();
    }

    private List<HoldResponse> list() {
        return holds.list().stream().map(HoldResponse::of).toList();
    }
}
