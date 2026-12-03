package com.example.backend.alert.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Alert(
        AlertId id,
        ServiceAccountId serviceAccount,
        ProjectKey project,
        @Nullable String alias,
        String message,
        String description,
        Priority priority,
        AlertStatus status,
        int occurrences,
        Instant createdAt,
        Instant lastOccurredAt,
        @Nullable UserId responder,
        @Nullable UserId acknowledgedBy,
        @Nullable Instant acknowledgedAt,
        @Nullable UserId closedBy,
        @Nullable Instant closedAt,
        @Nullable RequestKey request,
        int escalations) {}
