package com.example.backend.dataexport.application;

import com.example.backend.dataexport.domain.TenantExported;
import com.example.backend.identity.domain.User;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.application.TenantJobs;
import com.example.backend.tenant.application.Tenants;
import com.example.backend.tenant.domain.TenantId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@AdminOnly
public class TenantExport {

    private final Tenants tenants;
    private final TenantJobs jobs;
    private final TenantDataCopy copy;
    private final ApplicationEventPublisher events;

    public TenantExport(Tenants tenants, TenantJobs jobs, TenantDataCopy copy, ApplicationEventPublisher events) {
        this.tenants = tenants;
        this.jobs = jobs;
        this.copy = copy;
        this.events = events;
    }

    public String fileName() {
        TenantId tenant = CurrentTenant.require();
        return tenants.find(tenant)
                        .orElseThrow(() -> new IllegalStateException("the current tenant does not exist"))
                        .slug()
                        .value()
                + "-export.zip";
    }

    public void export(User actor, TableWriter writer) {
        events.publishEvent(new TenantExported(actor));
        var _ = jobs.within(CurrentTenant.require(), () -> {
            copy.copyTo(writer);
            return writer;
        });
    }
}
