package com.example.backend.asset.web;

import com.example.backend.asset.domain.Asset;
import com.example.backend.asset.domain.AssetAttribute;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AssetResponse(
        UUID id,
        UUID serviceAccountId,
        Type type,
        String name,
        @Nullable Owner owner,
        List<AssetAttribute> attributes,
        Instant createdAt,
        Instant updatedAt) {

    record Type(UUID id, String name) {}

    record Owner(UUID id, String displayName, String email) {}

    static AssetResponse of(Asset asset) {
        return new AssetResponse(
                asset.id().value(),
                asset.serviceAccount().value(),
                new Type(asset.typeId().value(), asset.typeName()),
                asset.name(),
                asset.owner() == null
                        ? null
                        : new Owner(
                                asset.owner().id().value(),
                                asset.owner().displayName(),
                                asset.owner().email()),
                asset.attributes(),
                asset.createdAt(),
                asset.updatedAt());
    }
}
