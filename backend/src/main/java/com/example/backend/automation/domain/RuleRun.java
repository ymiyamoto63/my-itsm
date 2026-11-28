package com.example.backend.automation.domain;

import com.example.backend.request.domain.RequestKey;
import java.time.Instant;

public record RuleRun(RequestKey request, Outcome outcome, String detail, Instant at) {

    public enum Outcome {
        SUCCEEDED,
        FAILED
    }
}
