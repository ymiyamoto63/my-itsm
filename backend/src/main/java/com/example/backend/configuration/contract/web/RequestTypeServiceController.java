package com.example.backend.configuration.contract.web;

import com.example.backend.configuration.contract.application.RequestTypeServiceBook;
import com.example.backend.configuration.contract.domain.RequestTypeIntake;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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

    record ServiceBody(@Nullable UUID serviceId, @Nullable UUID optionId) {}

    record ServiceRef(UUID id, String name) {}

    record TypeServiceResponse(
            @Nullable ServiceRef service, @Nullable ServiceRef option) {

        static TypeServiceResponse of(Optional<RequestTypeIntake> intake) {
            ServiceOption option = intake.map(RequestTypeIntake::option).orElse(null);
            return new TypeServiceResponse(
                    intake.map(found -> new ServiceRef(found.service().id().value(), found.serviceName()))
                            .orElse(null),
                    option == null
                            ? null
                            : new ServiceRef(option.id().value(), option.draft().name()));
        }
    }

    private final RequestTypeServiceBook book;

    RequestTypeServiceController(RequestTypeServiceBook book) {
        this.book = book;
    }

    @GetMapping("/api/support-desks/{key}/request-types/{typeId}/service")
    TypeServiceResponse get(@PathVariable String key, @PathVariable UUID typeId) {
        return TypeServiceResponse.of(book.intakeOf(new SupportDeskKey(key), new RequestTypeId(typeId)));
    }

    @PutMapping("/api/support-desks/{key}/request-types/{typeId}/service")
    TypeServiceResponse assign(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @RequestBody ServiceBody body) {
        UUID service = body.serviceId();
        UUID option = body.optionId();
        return TypeServiceResponse.of(book.assign(
                signedIn.user(),
                new SupportDeskKey(key),
                new RequestTypeId(typeId),
                service == null ? null : new ItServiceId(service),
                option == null ? null : new ServiceOptionId(option)));
    }
}
