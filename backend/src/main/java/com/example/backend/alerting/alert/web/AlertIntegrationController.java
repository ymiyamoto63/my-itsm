package com.example.backend.alerting.alert.web;

import com.example.backend.alerting.alert.application.AlertIntegrationAdministration;
import com.example.backend.alerting.alert.application.IssuedIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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
@RequestMapping("/api/support-desks/{key}/alert-integrations")
class AlertIntegrationController {

    record IntegrationBody(@NotNull String name) {}

    record IntegrationResponse(
            UUID id,
            String name,
            Instant createdAt,
            @Nullable Instant lastReceivedAt) {

        static IntegrationResponse of(AlertIntegration integration) {
            return new IntegrationResponse(
                    integration.id().value(),
                    integration.name(),
                    integration.createdAt(),
                    integration.lastReceivedAt());
        }
    }

    record CreatedResponse(IntegrationResponse integration, URI url) {}

    private final AlertIntegrationAdministration administration;

    AlertIntegrationController(AlertIntegrationAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<IntegrationResponse> list(@PathVariable String key) {
        return administration.list(new SupportDeskKey(key)).stream()
                .map(IntegrationResponse::of)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CreatedResponse create(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody IntegrationBody body) {
        IssuedIntegration issued = administration.create(new SupportDeskKey(key), body.name(), signedIn.user());
        return new CreatedResponse(IntegrationResponse.of(issued.integration()), issued.url());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        administration.delete(new SupportDeskKey(key), new AlertIntegrationId(id), signedIn.user());
    }
}
