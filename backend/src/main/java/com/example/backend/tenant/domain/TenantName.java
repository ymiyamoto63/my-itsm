package com.example.backend.tenant.domain;

import java.util.Optional;

public record TenantName(String value) {

    public static final int LIMIT = 100;

    public TenantName {
        if (value.isBlank() || !value.strip().equals(value) || value.length() > LIMIT) {
            throw new IllegalArgumentException("a tenant name is 1 to 100 characters without surrounding spaces");
        }
    }

    public static Optional<TenantName> parse(String text) {
        String name = text.strip();
        return name.isEmpty() || name.length() > LIMIT ? Optional.empty() : Optional.of(new TenantName(name));
    }
}
