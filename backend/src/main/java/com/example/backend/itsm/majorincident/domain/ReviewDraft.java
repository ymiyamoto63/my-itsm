package com.example.backend.itsm.majorincident.domain;

import com.example.backend.shared.domain.Text;

public record ReviewDraft(String cause, String actions) {

    public static final int LIMIT = 5_000;

    public ReviewDraft {
        cause = Text.required(cause, "cause", LIMIT);
        actions = Text.required(actions, "actions", LIMIT);
    }
}
