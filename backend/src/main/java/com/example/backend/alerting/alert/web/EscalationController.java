package com.example.backend.alerting.alert.web;

import com.example.backend.alerting.alert.application.EscalationSettings;
import com.example.backend.alerting.alert.domain.EscalationPolicy;
import com.example.backend.alerting.alert.domain.EscalationStep;
import com.example.backend.alerting.alert.domain.EscalationTarget;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support-desks/{key}/escalation")
class EscalationController {

    record StepBody(
            int afterMinutes,
            @NotNull EscalationTarget target,
            @Nullable UUID userId) {}

    record EscalationBody(@NotNull List<@Valid StepBody> steps) {

        EscalationPolicy toPolicy() {
            return new EscalationPolicy(steps.stream()
                    .map(step -> new EscalationStep(
                            step.afterMinutes(),
                            step.target(),
                            Optional.ofNullable(step.userId()).map(UserId::new).orElse(null)))
                    .toList());
        }
    }

    record Person(UUID id, String displayName) {}

    record StepResponse(
            int afterMinutes,
            EscalationTarget target,
            @Nullable Person user) {}

    record EscalationResponse(List<StepResponse> steps) {

        static EscalationResponse of(EscalationSettings.Escalation escalation) {
            Map<UserId, User> people = escalation.people();
            return new EscalationResponse(escalation.policy().steps().stream()
                    .map(step -> new StepResponse(
                            step.afterMinutes(),
                            step.target(),
                            Optional.ofNullable(step.user())
                                    .map(people::get)
                                    .map(user -> new Person(user.id().value(), user.displayName()))
                                    .orElse(null)))
                    .toList());
        }
    }

    private final EscalationSettings settings;

    EscalationController(EscalationSettings settings) {
        this.settings = settings;
    }

    @GetMapping
    EscalationResponse get(@PathVariable String key) {
        return EscalationResponse.of(settings.escalation(new SupportDeskKey(key)));
    }

    @PutMapping
    EscalationResponse save(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody EscalationBody body) {
        return EscalationResponse.of(settings.save(new SupportDeskKey(key), body.toPolicy(), signedIn.user()));
    }
}
