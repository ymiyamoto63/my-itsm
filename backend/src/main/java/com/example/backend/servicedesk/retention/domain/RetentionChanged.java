package com.example.backend.servicedesk.retention.domain;

import com.example.backend.platform.identity.domain.User;
import org.jspecify.annotations.Nullable;

public record RetentionChanged(
        User actor,
        @Nullable RetentionPolicy before,
        @Nullable RetentionPolicy after) {}
