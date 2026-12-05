package com.example.backend.alerting.alert.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Alert(
        AlertId id,
        SupportDeskKey supportDesk,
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
