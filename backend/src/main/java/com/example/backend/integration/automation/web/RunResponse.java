package com.example.backend.integration.automation.web;

import com.example.backend.integration.automation.domain.RuleRun;
import java.time.Instant;

record RunResponse(String requestKey, RuleRun.Outcome outcome, String detail, Instant at) {

    static RunResponse of(RuleRun run) {
        return new RunResponse(run.request().value(), run.outcome(), run.detail(), run.at());
    }
}
