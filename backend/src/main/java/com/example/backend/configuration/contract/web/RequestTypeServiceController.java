package com.example.backend.configuration.contract.web;

import com.example.backend.configuration.contract.application.RequestTypeServiceBook;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestTypeId;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RequestTypeServiceController {

    record ServiceBody(@Nullable UUID serviceId) {}

    record ServiceRef(UUID id, String name) {}

    record TypeServiceResponse(@Nullable ServiceRef service) {

        static TypeServiceResponse of(Optional<ItService> service) {
            return new TypeServiceResponse(service.map(found ->
                            new ServiceRef(found.id().value(), found.draft().name()))
                    .orElse(null));
        }
    }

    private final RequestTypeServiceBook book;

    RequestTypeServiceController(RequestTypeServiceBook book) {
        this.book = book;
    }

    @GetMapping("/api/projects/{key}/request-types/{typeId}/service")
    TypeServiceResponse get(@PathVariable String key, @PathVariable UUID typeId) {
        return TypeServiceResponse.of(book.serviceOf(new ProjectKey(key), new RequestTypeId(typeId)));
    }

    @PutMapping("/api/projects/{key}/request-types/{typeId}/service")
    TypeServiceResponse assign(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @RequestBody ServiceBody body) {
        UUID wanted = body.serviceId();
        return TypeServiceResponse.of(book.assign(
                signedIn.user(),
                new ProjectKey(key),
                new RequestTypeId(typeId),
                wanted == null ? null : new ItServiceId(wanted)));
    }
}
