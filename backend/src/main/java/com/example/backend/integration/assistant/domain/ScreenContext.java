package com.example.backend.integration.assistant.domain;

import com.example.backend.shared.domain.Text;
import org.jspecify.annotations.Nullable;

public record ScreenContext(Kind kind, String key, @Nullable String itService) {

    private static final int KEY_LIMIT = 100;

    public enum Kind {
        REQUEST,
        ARTICLE,
        ASSET,
        ALERT
    }

    public ScreenContext {
        key = Text.required(key, "context key", KEY_LIMIT);
        itService = itService == null ? null : Text.required(itService, "context service", KEY_LIMIT);
    }
}
