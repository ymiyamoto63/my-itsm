package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import com.example.backend.tenant.application.CurrentTenant;
import com.example.backend.tenant.application.TenantJobs;
import com.example.backend.tenant.domain.TenantId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TenantJobsTest extends ApiTest {

    @Autowired
    private TenantJobs jobs;

    @Test
    void scheduledJobsSkipSuspendedTenants() {
        TenantId running =
                createTenant("jobs-on-" + UUID.randomUUID().toString().substring(0, 8));
        TenantId suspended =
                createTenant("jobs-off-" + UUID.randomUUID().toString().substring(0, 8));
        assertThat(jdbc.sql("SELECT set_tenant_status(:id, 'SUSPENDED')")
                        .param("id", suspended.value())
                        .query(Boolean.class)
                        .single())
                .isTrue();
        List<TenantId> visited = new ArrayList<>();

        jobs.forEachTenant(() -> visited.add(CurrentTenant.get().orElseThrow()));

        assertThat(visited).contains(DEFAULT_TENANT, running).doesNotContain(suspended);
    }
}
