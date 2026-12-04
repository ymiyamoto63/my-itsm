package com.example.backend.servicedesk.request.web;

import com.example.backend.configuration.asset.domain.AssetId;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

record AssetLinksRequest(@NotNull List<@NotNull UUID> assetIds) {

    Set<AssetId> ids() {
        return assetIds.stream().map(AssetId::new).collect(Collectors.toSet());
    }
}
