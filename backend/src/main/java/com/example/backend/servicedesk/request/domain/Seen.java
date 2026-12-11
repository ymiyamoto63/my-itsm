package com.example.backend.servicedesk.request.domain;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

public record Seen<T>(@Nullable T value) {

    public boolean isStill(@Nullable T current) {
        return Objects.equals(value, current);
    }
}
