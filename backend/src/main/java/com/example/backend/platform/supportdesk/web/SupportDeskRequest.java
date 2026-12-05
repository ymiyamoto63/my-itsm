package com.example.backend.platform.supportdesk.web;

import jakarta.validation.constraints.NotNull;

record SupportDeskRequest(
        @NotNull String key, @NotNull String name, @NotNull String description) {}
