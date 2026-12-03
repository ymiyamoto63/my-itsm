package com.example.backend.serviceaccount.domain;

import com.example.backend.tenant.domain.ServiceAccountId;
import org.jspecify.annotations.Nullable;

public record ServiceAccount(
        ServiceAccountId id,
        String name,
        @Nullable Place site,
        @Nullable Place department,
        boolean isDefault) {}
