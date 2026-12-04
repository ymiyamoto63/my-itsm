package com.example.backend.platform.organization.web;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record NewOrganizationRequest(
        @NotNull String name, @Nullable UUID companyId) {}
