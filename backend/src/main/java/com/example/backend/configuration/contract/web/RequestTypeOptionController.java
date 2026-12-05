package com.example.backend.configuration.contract.web;

import com.example.backend.configuration.contract.application.RequestTypeOptionBook;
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
class RequestTypeOptionController {

    record OptionBody(@Nullable UUID optionId) {}

    record OptionRef(UUID id, String name) {}

    record TypeOptionResponse(@Nullable OptionRef option) {

        static TypeOptionResponse of(Optional<ServiceOption> option) {
            return new TypeOptionResponse(option.map(found ->
                            new OptionRef(found.id().value(), found.draft().name()))
                    .orElse(null));
        }
    }

    private final RequestTypeOptionBook book;

    RequestTypeOptionController(RequestTypeOptionBook book) {
        this.book = book;
    }

    @GetMapping("/api/support-desks/{key}/request-types/{typeId}/option")
    TypeOptionResponse get(@PathVariable String key, @PathVariable UUID typeId) {
        return TypeOptionResponse.of(book.optionOf(new SupportDeskKey(key), new RequestTypeId(typeId)));
    }

    @PutMapping("/api/support-desks/{key}/request-types/{typeId}/option")
    TypeOptionResponse assign(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @RequestBody OptionBody body) {
        UUID option = body.optionId();
        return TypeOptionResponse.of(book.assign(
                signedIn.user(),
                new SupportDeskKey(key),
                new RequestTypeId(typeId),
                option == null ? null : new ServiceOptionId(option)));
    }
}
