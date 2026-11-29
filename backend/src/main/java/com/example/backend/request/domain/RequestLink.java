package com.example.backend.request.domain;

public record RequestLink(RequestLinkId id, LinkKind kind, Direction direction, Linked other) {

    public enum Direction {
        OUTWARD,
        INWARD
    }

    public record Linked(RequestKey key, String summary, WorkflowStatus status) {}
}
