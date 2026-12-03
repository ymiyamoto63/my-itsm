package com.example.backend.tenant.application;

import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantName;
import com.example.backend.tenant.domain.TenantSlug;
import com.example.backend.tenant.domain.TenantStatus;
import java.util.List;
import java.util.Optional;

public interface Tenants {

    Optional<Tenant> findActiveBySlug(TenantSlug slug);

    Optional<Tenant> find(TenantId id);

    List<Tenant> active();

    List<Tenant> all();

    Optional<Tenant> create(TenantSlug slug, TenantName name);

    void renameCurrent(TenantName name);

    boolean setStatus(TenantId id, TenantStatus status);

    boolean deleteSuspended(TenantId id);
}
