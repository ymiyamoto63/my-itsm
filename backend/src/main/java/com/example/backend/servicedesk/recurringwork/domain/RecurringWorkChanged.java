package com.example.backend.servicedesk.recurringwork.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import org.jspecify.annotations.Nullable;

public record RecurringWorkChanged(
        User actor,
        ItServiceKey itService,
        @Nullable String before,
        @Nullable String after,
        String summary) {}
