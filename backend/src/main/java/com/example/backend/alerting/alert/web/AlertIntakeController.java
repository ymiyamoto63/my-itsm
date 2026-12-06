package com.example.backend.alerting.alert.web;

import com.example.backend.alerting.alert.application.AlertIntake;
import com.example.backend.alerting.alert.domain.AlertId;
import com.example.backend.alerting.alert.domain.IncomingAlert;
import com.example.backend.alerting.alert.domain.IntakeOutcome;
import com.example.backend.platform.identity.domain.SecretToken;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AlertIntakeController {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AlertBody(
            @NotNull String summary,
            @Nullable String details,
            @Nullable String key,
            @Nullable String priority,
            @Nullable Boolean resolved) {}

    record OutcomeResponse(
            IntakeOutcome.Kind outcome, @Nullable UUID alert) {}

    private final AlertIntake intake;

    AlertIntakeController(AlertIntake intake) {
        this.intake = intake;
    }

    @PostMapping("/api/alert-intake/{secret}")
    ResponseEntity<OutcomeResponse> receive(@PathVariable String secret, @Valid @RequestBody AlertBody body) {
        IntakeOutcome outcome = intake.receive(
                new SecretToken(secret),
                IncomingAlert.of(
                        body.summary(),
                        body.details(),
                        body.key(),
                        body.priority(),
                        Boolean.TRUE.equals(body.resolved())));
        return ResponseEntity.status(outcome.kind() == IntakeOutcome.Kind.CREATED ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new OutcomeResponse(
                        outcome.kind(),
                        Optional.ofNullable(outcome.alert()).map(AlertId::value).orElse(null)));
    }
}
