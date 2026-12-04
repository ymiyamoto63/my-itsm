package com.example.backend.servicedesk.triage.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.triage.application.Triage;
import com.example.backend.servicedesk.triage.domain.Assessment;
import com.example.backend.servicedesk.triage.domain.ImpactLevel;
import com.example.backend.servicedesk.triage.domain.Urgency;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TriageController {

    record AssessmentBody(
            @NotNull ImpactLevel impact, @NotNull Urgency urgency) {}

    record AssessmentResponse(
            @Nullable String impact,
            @Nullable String urgency,
            @Nullable String priority) {

        static AssessmentResponse of(@Nullable Assessment assessment) {
            return assessment == null
                    ? new AssessmentResponse(null, null, null)
                    : new AssessmentResponse(
                            assessment.impact().name(),
                            assessment.urgency().name(),
                            assessment.priority().name());
        }
    }

    private final Triage triage;

    TriageController(Triage triage) {
        this.triage = triage;
    }

    @GetMapping("/api/requests/{key}/assessment")
    AssessmentResponse get(@PathVariable String key) {
        return AssessmentResponse.of(triage.of(RequestKey.parse(key)).orElse(null));
    }

    @PutMapping("/api/requests/{key}/assessment")
    AssessmentResponse assess(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody AssessmentBody body) {
        return AssessmentResponse.of(
                triage.assess(signedIn.user(), RequestKey.parse(key), new Assessment(body.impact(), body.urgency())));
    }
}
