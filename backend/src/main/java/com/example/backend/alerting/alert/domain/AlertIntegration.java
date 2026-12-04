package com.example.backend.alerting.alert.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record AlertIntegration(
        AlertIntegrationId id,
        String name,
        Instant createdAt,
        @Nullable Instant lastReceivedAt) {}
