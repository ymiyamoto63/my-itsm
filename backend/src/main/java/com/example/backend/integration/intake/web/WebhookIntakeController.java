package com.example.backend.integration.intake.web;

import com.example.backend.integration.intake.application.WebhookIntake;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WebhookIntakeController {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SubmissionBody(@NotNull String summary, @Nullable String details) {

        RequestContent toContent() {
            return new RequestContent(summary, details == null ? "" : details, List.of());
        }
    }

    record CreatedResponse(String request) {}

    private final WebhookIntake intake;

    WebhookIntakeController(WebhookIntake intake) {
        this.intake = intake;
    }

    @PostMapping("/api/webhooks/{secret}")
    @ResponseStatus(HttpStatus.CREATED)
    CreatedResponse receive(@PathVariable String secret, @Valid @RequestBody SubmissionBody body) {
        return new CreatedResponse(
                intake.receive(new SecretToken(secret), body.toContent()).value());
    }
}
