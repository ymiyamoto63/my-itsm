package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.itservice.domain.RequestType;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record PastRequest(
        ImportedOrigin origin,
        @Nullable RequestType type,
        Priority priority,
        String summary,
        String details,
        Instant createdAt,
        Instant closedAt,
        String log) {}
