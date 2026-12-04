package com.example.backend.integration.intake.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;

public record WebhookOutcome(Kind kind, RequestKey request) {

    public enum Kind {
        CREATED,
        COMMENTED
    }
}
