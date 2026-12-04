package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.domain.AssetDraft;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AssetRequest(
        @NotNull UUID typeId,
        @NotNull String name,
        @Nullable String owner,
        @NotNull Map<@NotNull String, @NotNull String> attributes) {

    AssetDraft toDraft() {
        return new AssetDraft(new AssetTypeId(typeId), name, ownerEmail(), attributes);
    }

    private @Nullable EmailAddress ownerEmail() {
        if (owner == null || owner.isBlank()) {
            return null;
        }
        return EmailAddress.parse(owner)
                .orElseThrow(() -> new InvalidInputException(owner + " is not an email address"));
    }
}
