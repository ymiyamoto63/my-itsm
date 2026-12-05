package com.example.backend.platform.itservice.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.application.IssuedWebhook;
import com.example.backend.platform.itservice.application.WebhookAdministration;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.RequestWebhook;
import com.example.backend.platform.itservice.domain.RequestWebhookId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/services/{key}/webhooks")
class WebhookController {

    record WebhookBody(@NotNull String name, @NotNull UUID requestTypeId) {}

    record WebhookResponse(
            UUID id,
            String name,
            UUID requestTypeId,
            Instant createdAt,
            @Nullable Instant lastReceivedAt) {

        static WebhookResponse of(RequestWebhook webhook) {
            return new WebhookResponse(
                    webhook.id().value(),
                    webhook.name(),
                    webhook.requestTypeId().value(),
                    webhook.createdAt(),
                    webhook.lastReceivedAt());
        }
    }

    record CreatedResponse(WebhookResponse webhook, URI url) {}

    private final WebhookAdministration administration;

    WebhookController(WebhookAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<WebhookResponse> list(@PathVariable String key) {
        return administration.list(new ItServiceKey(key)).stream()
                .map(WebhookResponse::of)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CreatedResponse create(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody WebhookBody body) {
        IssuedWebhook issued = administration.create(
                new ItServiceKey(key), body.name(), new RequestTypeId(body.requestTypeId()), signedIn.user());
        return new CreatedResponse(WebhookResponse.of(issued.webhook()), issued.url());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        administration.delete(new ItServiceKey(key), new RequestWebhookId(id), signedIn.user());
    }
}
