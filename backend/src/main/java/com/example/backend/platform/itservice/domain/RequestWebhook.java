package com.example.backend.platform.itservice.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record RequestWebhook(
        RequestWebhookId id,
        String name,
        RequestTypeId requestTypeId,
        Instant createdAt,
        @Nullable Instant lastReceivedAt) {}
