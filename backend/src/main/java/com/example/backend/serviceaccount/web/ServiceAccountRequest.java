package com.example.backend.serviceaccount.web;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ServiceAccountRequest(
        @NotNull String name,
        @Nullable UUID siteId,
        @Nullable UUID departmentId) {}
