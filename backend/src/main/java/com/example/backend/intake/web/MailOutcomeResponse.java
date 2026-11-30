package com.example.backend.intake.web;

import com.example.backend.intake.domain.MailOutcome;
import com.example.backend.request.domain.RequestKey;
import org.jspecify.annotations.Nullable;

record MailOutcomeResponse(
        MailOutcome.Kind outcome, @Nullable String request) {

    static MailOutcomeResponse of(MailOutcome outcome) {
        RequestKey request = outcome.request();
        return new MailOutcomeResponse(outcome.kind(), request == null ? null : request.value());
    }
}
