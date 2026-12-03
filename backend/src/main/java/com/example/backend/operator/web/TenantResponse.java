package com.example.backend.operator.web;

import com.example.backend.operator.application.TenantConsole.TenantSummary;
import com.example.backend.operator.domain.TenantUsage;
import com.example.backend.tenant.domain.TenantStatus;
import java.time.Instant;
import java.util.UUID;

record TenantResponse(UUID id, String slug, String name, TenantStatus status, Instant createdAt, TenantUsage usage) {

    static TenantResponse of(TenantSummary summary) {
        return new TenantResponse(
                summary.tenant().id().value(),
                summary.tenant().slug().value(),
                summary.tenant().name().value(),
                summary.tenant().status(),
                summary.tenant().createdAt(),
                summary.usage());
    }
}
