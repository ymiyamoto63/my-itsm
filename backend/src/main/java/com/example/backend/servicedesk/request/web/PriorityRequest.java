package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.Seen;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

record PriorityRequest(
        @NotNull Priority priority, @Valid @Nullable SeenPriority seen) {

    record SeenPriority(@NotNull Priority priority) {}

    @Nullable
    Seen<Priority> seenPriority() {
        return seen == null ? null : new Seen<>(seen.priority());
    }
}
