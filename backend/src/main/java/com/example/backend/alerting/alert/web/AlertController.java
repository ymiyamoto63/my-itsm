package com.example.backend.alerting.alert.web;

import com.example.backend.alerting.alert.application.AlertDesk;
import com.example.backend.alerting.alert.application.AlertListing;
import com.example.backend.alerting.alert.domain.Alert;
import com.example.backend.alerting.alert.domain.AlertId;
import com.example.backend.alerting.alert.domain.AlertStatus;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AlertController {

    record RequestBodyOfAlert(@NotNull UUID requestTypeId) {}

    record Person(UUID id, String displayName) {}

    record AlertResponse(
            UUID id,
            String supportDesk,
            @Nullable String key,
            String summary,
            String details,
            Priority priority,
            AlertStatus status,
            int occurrences,
            Instant createdAt,
            Instant lastOccurredAt,
            @Nullable Person responder,
            @Nullable Person acknowledgedBy,
            @Nullable Instant acknowledgedAt,
            @Nullable Person closedBy,
            @Nullable Instant closedAt,
            @Nullable String request,
            int escalations) {

        static AlertResponse of(Alert alert, Map<UserId, User> people) {
            return new AlertResponse(
                    alert.id().value(),
                    alert.supportDesk().value(),
                    alert.alias(),
                    alert.message(),
                    alert.description(),
                    alert.priority(),
                    alert.status(),
                    alert.occurrences(),
                    alert.createdAt(),
                    alert.lastOccurredAt(),
                    person(alert.responder(), people),
                    person(alert.acknowledgedBy(), people),
                    alert.acknowledgedAt(),
                    person(alert.closedBy(), people),
                    alert.closedAt(),
                    Optional.ofNullable(alert.request()).map(RequestKey::value).orElse(null),
                    alert.escalations());
        }

        private static @Nullable Person person(@Nullable UserId id, Map<UserId, User> people) {
            return Optional.ofNullable(id)
                    .map(people::get)
                    .map(user -> new Person(user.id().value(), user.displayName()))
                    .orElse(null);
        }
    }

    private final AlertDesk desk;

    AlertController(AlertDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/support-desks/{key}/alerts")
    List<AlertResponse> list(@PathVariable String key, @RequestParam(defaultValue = "OPEN") AlertStatus status) {
        return responsesOf(desk.list(new SupportDeskKey(key), status));
    }

    @GetMapping("/api/alerts/{id}")
    AlertResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return single(desk.get(new AlertId(id), signedIn.user()));
    }

    @PostMapping("/api/alerts/{id}/acknowledge")
    AlertResponse acknowledge(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return single(desk.acknowledge(new AlertId(id), signedIn.user()));
    }

    @PostMapping("/api/alerts/{id}/close")
    AlertResponse close(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return single(desk.close(new AlertId(id), signedIn.user()));
    }

    @PostMapping("/api/alerts/{id}/request")
    AlertResponse openRequest(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody RequestBodyOfAlert body) {
        return single(desk.openRequest(new AlertId(id), new RequestTypeId(body.requestTypeId()), signedIn.user()));
    }

    private static List<AlertResponse> responsesOf(AlertListing listing) {
        return listing.alerts().stream()
                .map(alert -> AlertResponse.of(alert, listing.people()))
                .toList();
    }

    private static AlertResponse single(AlertListing listing) {
        return responsesOf(listing).getFirst();
    }
}
