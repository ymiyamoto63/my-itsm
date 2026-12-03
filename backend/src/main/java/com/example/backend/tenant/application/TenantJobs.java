package com.example.backend.tenant.application;

import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.domain.Tenant;
import com.example.backend.tenant.domain.TenantId;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class TenantJobs {

    private static final Logger LOG = LoggerFactory.getLogger(TenantJobs.class);

    private final Tenants tenants;

    TenantJobs(Tenants tenants) {
        this.tenants = tenants;
    }

    public void forEachTenant(Runnable job) {
        for (Tenant tenant : tenants.active()) {
            try {
                run(tenant.id(), job);
            } catch (RuntimeException e) {
                LOG.error("a scheduled job failed for tenant {}", tenant.slug().value(), e);
            }
        }
    }

    public void run(TenantId tenant, Runnable work) {
        try (var _ = CurrentTenant.enter(tenant);
                var _ = CurrentServiceAccounts.enter(Visibility.everything(Optional.empty()))) {
            work.run();
        }
    }

    public <T> T within(TenantId tenant, Supplier<T> work) {
        try (var _ = CurrentTenant.enter(tenant);
                var _ = CurrentServiceAccounts.enter(Visibility.everything(Optional.empty()))) {
            return work.get();
        }
    }
}
