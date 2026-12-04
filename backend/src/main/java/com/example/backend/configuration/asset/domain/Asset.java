package com.example.backend.configuration.asset.domain;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record Asset(
        AssetId id,
        AssetTypeId typeId,
        String typeName,
        String name,
        @Nullable AssetOwner owner,
        List<AssetAttribute> attributes,
        Instant createdAt,
        Instant updatedAt) {

    public Asset {
        attributes = List.copyOf(attributes);
    }
}
