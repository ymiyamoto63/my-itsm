package com.example.backend.servicedesk.request.domain;

import org.jspecify.annotations.Nullable;

public record ImportedOrigin(
        String key,
        @Nullable String reporter,
        @Nullable String customer,
        @Nullable String assignee) {

    public static final int KEY_LIMIT = 100;
    public static final int NAME_LIMIT = 255;
}
