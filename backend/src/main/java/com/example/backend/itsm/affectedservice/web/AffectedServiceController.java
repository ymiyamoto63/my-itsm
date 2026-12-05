package com.example.backend.itsm.affectedservice.web;

import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.itsm.affectedservice.application.AffectedServices;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AffectedServiceController {

    record LinksBody(@NotNull List<@NotNull UUID> serviceIds) {

        Set<ItServiceId> ids() {
            return serviceIds.stream().map(ItServiceId::new).collect(Collectors.toSet());
        }
    }

    record LinkedService(UUID id, String name, List<String> owners) {

        static LinkedService of(CatalogEntry service) {
            return new LinkedService(
                    service.id().value(),
                    service.name(),
                    service.owners().stream().map(Participant::displayName).toList());
        }
    }

    record Status(String name, StatusCategory category) {}

    record AffectedRequest(
            String key,
            String summary,
            WorkCategory workCategory,
            Priority priority,
            Status status,
            @Nullable String assignee,
            Instant updatedAt) {

        static AffectedRequest of(ServiceRequest request) {
            Participant assignee = request.assignee();
            return new AffectedRequest(
                    request.key().value(),
                    request.content().summary(),
                    request.workCategory(),
                    request.priority(),
                    new Status(request.status().name(), request.status().category()),
                    assignee == null ? null : assignee.displayName(),
                    request.updatedAt());
        }
    }

    private final AffectedServices affected;

    AffectedServiceController(AffectedServices affected) {
        this.affected = affected;
    }

    @GetMapping("/api/requests/{key}/services/suggested")
    List<LinkedService> suggested(@PathVariable String key) {
        return affected.suggestedFor(RequestKey.parse(key)).stream()
                .map(LinkedService::of)
                .toList();
    }

    @GetMapping("/api/requests/{key}/services")
    List<LinkedService> services(@PathVariable String key) {
        return affected.servicesOf(RequestKey.parse(key)).stream()
                .map(LinkedService::of)
                .toList();
    }

    @PutMapping("/api/requests/{key}/services")
    List<LinkedService> link(@PathVariable String key, @Valid @RequestBody LinksBody body) {
        return affected.link(RequestKey.parse(key), body.ids()).stream()
                .map(LinkedService::of)
                .toList();
    }

    @GetMapping("/api/service-catalog/{id}/open-requests")
    List<AffectedRequest> openRequests(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        return affected.openRequestsAffecting(signedIn.user(), new ItServiceId(id)).stream()
                .map(AffectedRequest::of)
                .toList();
    }

    @GetMapping("/api/service-catalog/open-request-counts")
    Map<UUID, Integer> openRequestCounts() {
        return affected.openRequestCounts().entrySet().stream()
                .collect(Collectors.toMap(entry -> entry.getKey().value(), Map.Entry::getValue));
    }
}
