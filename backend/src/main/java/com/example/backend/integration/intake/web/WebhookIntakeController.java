package com.example.backend.integration.intake.web;

import com.example.backend.integration.intake.application.WebhookIntake;
import com.example.backend.integration.intake.domain.WebhookAlert;
import com.example.backend.integration.intake.domain.WebhookOutcome;
import com.example.backend.platform.identity.domain.SecretToken;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WebhookIntakeController {

    record AlertBody(
            @NotNull String summary,
            @Nullable String details,
            @Nullable String key) {}

    record OutcomeResponse(WebhookOutcome.Kind outcome, String request) {}

    private final WebhookIntake intake;

    WebhookIntakeController(WebhookIntake intake) {
        this.intake = intake;
    }

    @PostMapping("/api/webhooks/{secret}")
    ResponseEntity<OutcomeResponse> receive(@PathVariable String secret, @Valid @RequestBody AlertBody body) {
        WebhookOutcome outcome =
                intake.receive(new SecretToken(secret), WebhookAlert.of(body.summary(), body.details(), body.key()));
        return ResponseEntity.status(outcome.kind() == WebhookOutcome.Kind.CREATED ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new OutcomeResponse(outcome.kind(), outcome.request().value()));
    }
}
