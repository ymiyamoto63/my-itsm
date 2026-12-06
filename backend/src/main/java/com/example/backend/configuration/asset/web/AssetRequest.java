package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.domain.AssetDraft;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AssetRequest(
        @NotNull UUID typeId,
        @NotNull String name,
        @Nullable String owner,
        @Nullable @Valid Customer customer,
        @NotNull Map<@NotNull String, @NotNull String> attributes) {

    record Customer(
            @NotNull CustomerScope.Kind kind, @NotNull UUID id) {}

    AssetDraft toDraft() {
        return new AssetDraft(
                new AssetTypeId(typeId),
                name,
                ownerEmail(),
                customer == null ? null : new CustomerScopeId(customer.kind(), customer.id()),
                attributes);
    }

    private @Nullable EmailAddress ownerEmail() {
        if (owner == null || owner.isBlank()) {
            return null;
        }
        return EmailAddress.parse(owner)
                .orElseThrow(() -> new InvalidInputException(owner + " is not an email address"));
    }
}
