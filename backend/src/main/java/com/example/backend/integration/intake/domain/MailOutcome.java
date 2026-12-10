package com.example.backend.integration.intake.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;
import org.jspecify.annotations.Nullable;

public record MailOutcome(Kind kind, @Nullable RequestKey request) {

    public enum Kind {
        CREATED,
        COMMENTED,
        DUPLICATE,
        AUTOMATED,
        NO_SERVICE,
        UNKNOWN_SENDER,
        NOT_ADMITTED,
        EMPTY_REPLY,
        NO_APPROVER
    }

    public static MailOutcome ignored(Kind kind) {
        return new MailOutcome(kind, null);
    }
}
