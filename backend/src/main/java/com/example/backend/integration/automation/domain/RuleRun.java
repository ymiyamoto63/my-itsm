package com.example.backend.integration.automation.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.Instant;

public record RuleRun(RequestKey request, Outcome outcome, String detail, Instant at) {

    public enum Outcome {
        SUCCEEDED,
        FAILED
    }
}
