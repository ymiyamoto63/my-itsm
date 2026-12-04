package com.example.backend.integration.intake.web;

import com.example.backend.integration.intake.domain.MailOutcome;
import com.example.backend.servicedesk.request.domain.RequestKey;
import org.jspecify.annotations.Nullable;

record MailOutcomeResponse(
        MailOutcome.Kind outcome, @Nullable String request) {

    static MailOutcomeResponse of(MailOutcome outcome) {
        RequestKey request = outcome.request();
        return new MailOutcomeResponse(outcome.kind(), request == null ? null : request.value());
    }
}
