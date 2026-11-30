package com.example.backend.intake.domain;

import com.example.backend.request.domain.RequestKey;

public record WebhookOutcome(Kind kind, RequestKey request) {

    public enum Kind {
        CREATED,
        COMMENTED
    }
}
