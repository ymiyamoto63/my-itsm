package com.example.backend.configuration.servicecatalog.web;

import com.example.backend.configuration.servicecatalog.application.ServiceCatalog;
import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ServiceCatalogController {

    record TierBody(@NotNull ServiceTier tier) {}

    record Person(UUID id, String displayName) {}

    record ServiceResponse(
            UUID id, String key, String name, String description, ServiceTier tier, List<Person> owners) {

        static ServiceResponse of(CatalogEntry service) {
            return new ServiceResponse(
                    service.id().value(),
                    service.key().value(),
                    service.name(),
                    service.description(),
                    service.tier(),
                    service.owners().stream()
                            .map(owner -> new Person(owner.id().value(), owner.displayName()))
                            .toList());
        }
    }

    private final ServiceCatalog catalog;

    ServiceCatalogController(ServiceCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/service-catalog")
    List<ServiceResponse> list(@AuthenticationPrincipal SignedInUser signedIn) {
        return catalog.list(signedIn.user()).stream().map(ServiceResponse::of).toList();
    }

    @PutMapping("/api/service-catalog/{id}/tier")
    ServiceResponse changeTier(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody TierBody body) {
        return ServiceResponse.of(catalog.changeTier(new ItServiceId(id), body.tier(), signedIn.user()));
    }
}
