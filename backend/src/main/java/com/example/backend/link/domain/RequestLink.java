package com.example.backend.link.domain;

import com.example.backend.request.domain.RequestKey;
import com.example.backend.workflow.domain.WorkflowStatus;

public record RequestLink(RequestLinkId id, LinkKind kind, Direction direction, Linked other) {

    public enum Direction {
        OUTWARD,
        INWARD
    }

    public record Linked(RequestKey key, String summary, WorkflowStatus status) {}
}
