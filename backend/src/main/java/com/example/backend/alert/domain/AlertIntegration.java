package com.example.backend.alert.domain;

import com.example.backend.tenant.domain.ServiceAccountId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record AlertIntegration(
        AlertIntegrationId id,
        String name,
        ServiceAccountId serviceAccount,
        Instant createdAt,
        @Nullable Instant lastReceivedAt) {}
