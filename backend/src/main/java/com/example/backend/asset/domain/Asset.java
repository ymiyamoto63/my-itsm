package com.example.backend.asset.domain;

import com.example.backend.tenant.domain.ServiceAccountId;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record Asset(
        AssetId id,
        ServiceAccountId serviceAccount,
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
