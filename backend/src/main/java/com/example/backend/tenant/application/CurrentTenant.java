package com.example.backend.tenant.application;

import com.example.backend.tenant.domain.TenantId;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public final class CurrentTenant {

    private static final ThreadLocal<TenantId> TENANT = new ThreadLocal<>();

    private CurrentTenant() {}

    public static Optional<TenantId> get() {
        return Optional.ofNullable(TENANT.get());
    }

    public static TenantId require() {
        return get().orElseThrow(() -> new IllegalStateException("no tenant is selected for this work"));
    }

    public static Scope enter(TenantId tenant) {
        return replace(tenant);
    }

    public static Scope leave() {
        return replace(null);
    }

    private static Scope replace(@Nullable TenantId tenant) {
        TenantId previous = TENANT.get();
        TENANT.set(tenant);
        return () -> TENANT.set(previous);
    }

    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
