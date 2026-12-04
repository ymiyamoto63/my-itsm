package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.UserId;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AssignRequest(@Nullable UUID assigneeId) {

    @Nullable
    UserId assignee() {
        return assigneeId == null ? null : new UserId(assigneeId);
    }
}
