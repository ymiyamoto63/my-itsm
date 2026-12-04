package com.example.backend.servicedesk.link.domain;

import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.domain.RequestKey;

public record RequestLink(RequestLinkId id, LinkKind kind, Direction direction, Linked other) {

    public enum Direction {
        OUTWARD,
        INWARD
    }

    public record Linked(RequestKey key, String summary, WorkflowStatus status) {}
}
