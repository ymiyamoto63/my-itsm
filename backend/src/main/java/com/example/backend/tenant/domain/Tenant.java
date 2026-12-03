package com.example.backend.tenant.domain;

import java.time.Instant;

public record Tenant(TenantId id, TenantSlug slug, TenantName name, TenantStatus status, Instant createdAt) {

    public boolean isActive() {
        return status == TenantStatus.ACTIVE;
    }
}
