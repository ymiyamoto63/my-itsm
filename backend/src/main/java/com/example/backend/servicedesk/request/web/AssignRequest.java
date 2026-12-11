package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.domain.Seen;
import jakarta.validation.Valid;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AssignRequest(
        @Nullable UUID assigneeId, @Valid @Nullable SeenAssignee seen) {

    record SeenAssignee(@Nullable UUID assigneeId) {}

    @Nullable
    UserId assignee() {
        return userId(assigneeId);
    }

    @Nullable
    Seen<UserId> seenAssignee() {
        return seen == null ? null : new Seen<>(userId(seen.assigneeId()));
    }

    private static @Nullable UserId userId(@Nullable UUID id) {
        return id == null ? null : new UserId(id);
    }
}
