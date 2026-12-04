package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.domain.AssetType;
import com.example.backend.configuration.asset.domain.AssetTypeDraft;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AssetTypeBody(
        @Nullable UUID id, @NotNull String name, @NotNull List<@NotNull String> attributes) {

    AssetTypeDraft toDraft() {
        return new AssetTypeDraft(name, attributes);
    }

    static AssetTypeBody of(AssetType type) {
        return new AssetTypeBody(type.id().value(), type.name(), type.attributes());
    }
}
