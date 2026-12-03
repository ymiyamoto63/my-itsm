package com.example.backend.serviceaccount.domain;

import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record ServiceAccount(
        ServiceAccountId id,
        String name,
        @Nullable Place site,
        @Nullable Place department,
        boolean isDefault) {

    public Optional<PlaceId> siteId() {
        return Optional.ofNullable(site).map(Place::id);
    }

    public Optional<PlaceId> departmentId() {
        return Optional.ofNullable(department).map(Place::id);
    }
}
