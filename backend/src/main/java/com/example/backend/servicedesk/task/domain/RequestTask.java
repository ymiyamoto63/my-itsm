package com.example.backend.servicedesk.task.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.team.domain.TeamRef;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record RequestTask(
        TaskId id,
        String title,
        @Nullable TeamRef team,
        @Nullable Participant assignee,
        TaskStatus status,
        @Nullable Participant createdBy,
        Instant createdAt,
        @Nullable Instant completedAt) {}
