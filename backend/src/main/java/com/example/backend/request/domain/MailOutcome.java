package com.example.backend.request.domain;

import org.jspecify.annotations.Nullable;

public record MailOutcome(Kind kind, @Nullable RequestKey request) {

    public enum Kind {
        CREATED,
        COMMENTED,
        DUPLICATE,
        AUTOMATED,
        NO_PROJECT,
        UNKNOWN_SENDER,
        EMPTY_REPLY
    }

    public static MailOutcome ignored(Kind kind) {
        return new MailOutcome(kind, null);
    }
}
