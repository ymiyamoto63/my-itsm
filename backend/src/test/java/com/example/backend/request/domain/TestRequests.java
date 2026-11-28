package com.example.backend.request.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public final class TestRequests {

    private TestRequests() {}

    public static WorkflowStatus status(StatusCategory category) {
        return new WorkflowStatus(new StatusId(UUID.randomUUID()), category.name(), category);
    }

    public static StatusLabel label(StatusCategory category) {
        return new StatusLabel(category.name(), category);
    }

    public static ServiceRequest request(
            RequestKey key,
            WorkflowStatus status,
            Priority priority,
            Participant reporter,
            @Nullable Participant assignee,
            Instant createdAt) {
        return new ServiceRequest(
                new RequestId(UUID.randomUUID()),
                key,
                "相談",
                new RequestContent("PC が動かない", "", List.of()),
                status,
                List.of(),
                priority,
                reporter,
                assignee,
                null,
                createdAt,
                createdAt);
    }
}
