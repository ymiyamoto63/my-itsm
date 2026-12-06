package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.domain.AssetTypeDraft;
import jakarta.validation.constraints.NotNull;
import java.util.List;

record AssetTypeBody(@NotNull String name, @NotNull List<@NotNull String> attributes) {

    AssetTypeDraft toDraft() {
        return new AssetTypeDraft(name, attributes);
    }
}
