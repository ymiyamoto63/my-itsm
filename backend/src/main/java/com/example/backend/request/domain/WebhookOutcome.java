package com.example.backend.request.domain;

public record WebhookOutcome(Kind kind, RequestKey request) {

    public enum Kind {
        CREATED,
        COMMENTED
    }
}
