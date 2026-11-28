package com.example.backend.request.domain;

import com.example.backend.identity.domain.User;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ServiceRequest(
        RequestId id,
        RequestKey key,
        String requestTypeName,
        RequestContent content,
        RequestStatus status,
        Priority priority,
        Participant reporter,
        @Nullable Participant assignee,
        Instant createdAt,
        Instant updatedAt) {

    public boolean isVisibleTo(User viewer) {
        return viewer.role().isStaff() || reporter.id().equals(viewer.id());
    }
}
