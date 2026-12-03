package com.example.backend.tenant.application;

import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import com.example.backend.tenant.domain.TenantSlug;
import java.util.List;
import java.util.Optional;

public interface Tenants {

    Optional<Tenant> findBySlug(TenantSlug slug);

    Optional<Tenant> find(TenantId id);

    List<Tenant> all();
}
