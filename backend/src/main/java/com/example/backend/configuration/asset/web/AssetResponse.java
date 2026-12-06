package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.domain.Asset;
import com.example.backend.configuration.asset.domain.AssetAttribute;
import com.example.backend.platform.organization.domain.CustomerScope;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AssetResponse(
        UUID id,
        Type type,
        String name,
        @Nullable Owner owner,
        @Nullable CustomerScope customer,
        List<AssetAttribute> attributes,
        Instant createdAt,
        Instant updatedAt) {

    record Type(UUID id, String name) {}

    record Owner(UUID id, String displayName, String email) {}

    static AssetResponse of(Asset asset) {
        return new AssetResponse(
                asset.id().value(),
                new Type(asset.typeId().value(), asset.typeName()),
                asset.name(),
                asset.owner() == null
                        ? null
                        : new Owner(
                                asset.owner().id().value(),
                                asset.owner().displayName(),
                                asset.owner().email()),
                asset.customer(),
                asset.attributes(),
                asset.createdAt(),
                asset.updatedAt());
    }
}
