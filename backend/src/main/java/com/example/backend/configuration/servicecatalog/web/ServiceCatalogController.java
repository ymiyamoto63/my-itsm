package com.example.backend.configuration.servicecatalog.web;

import com.example.backend.configuration.servicecatalog.application.ServiceCatalog;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceDraft;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.configuration.servicecatalog.domain.SupportDesk;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
class ServiceCatalogController {

    record ServiceBody(
            @NotNull String name,
            @NotNull String description,
            @NotNull ServiceTier tier,
            @Nullable UUID ownerId,
            @Nullable String supportDesk) {

        ItServiceDraft toDraft() {
            return new ItServiceDraft(
                    name,
                    description,
                    tier,
                    ownerId == null ? null : new UserId(ownerId),
                    supportDesk == null ? null : new SupportDeskKey(supportDesk));
        }
    }

    record Person(UUID id, String displayName) {}

    record SupportDeskResponse(String key, String name) {}

    record ServiceResponse(
            UUID id,
            String name,
            String description,
            ServiceTier tier,
            @Nullable Person owner,
            @Nullable SupportDeskResponse supportDesk) {

        static ServiceResponse of(ItService service) {
            ItServiceDraft draft = service.draft();
            Participant owner = service.owner();
            SupportDesk supportDesk = service.supportDesk();
            return new ServiceResponse(
                    service.id().value(),
                    draft.name(),
                    draft.description(),
                    draft.tier(),
                    owner == null ? null : new Person(owner.id().value(), owner.displayName()),
                    supportDesk == null
                            ? null
                            : new SupportDeskResponse(supportDesk.key().value(), supportDesk.name()));
        }
    }

    private final ServiceCatalog catalog;

    ServiceCatalogController(ServiceCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/services")
    List<ServiceResponse> list() {
        return catalog.list().stream().map(ServiceResponse::of).toList();
    }

    @PostMapping("/api/services")
    @ResponseStatus(HttpStatus.CREATED)
    ServiceResponse create(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ServiceBody body) {
        return ServiceResponse.of(catalog.create(body.toDraft(), signedIn.user()));
    }

    @PutMapping("/api/services/{id}")
    ServiceResponse change(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody ServiceBody body) {
        return ServiceResponse.of(catalog.change(new ItServiceId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/api/services/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        catalog.delete(new ItServiceId(id), signedIn.user());
    }
}
