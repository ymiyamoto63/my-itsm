package com.example.backend.tenant.domain;

import java.util.Optional;
import java.util.regex.Pattern;

public record TenantSlug(String value) {

    private static final Pattern SHAPE = Pattern.compile("[a-z0-9]([a-z0-9-]{0,30}[a-z0-9])?");

    public TenantSlug {
        if (!SHAPE.matcher(value).matches()) {
            throw new IllegalArgumentException("a tenant slug is 1 to 32 lowercase letters, digits or hyphens");
        }
    }

    public static Optional<TenantSlug> parse(String text) {
        return SHAPE.matcher(text).matches() ? Optional.of(new TenantSlug(text)) : Optional.empty();
    }
}
