package com.example.backend.tenant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.tenant.domain.TenantId;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CurrentTenantTest {

    private final TenantId tenant = new TenantId(UUID.randomUUID());

    @Test
    void workThatNeedsATenantFailsWithoutOne() {
        try (var _ = CurrentTenant.leave()) {
            assertThatThrownBy(CurrentTenant::require)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("no tenant is selected for this work");
        }
    }

    @Test
    void leavingATenantRestoresItAfterwards() {
        try (var _ = CurrentTenant.enter(tenant)) {
            try (var _ = CurrentTenant.leave()) {
                assertThat(CurrentTenant.get()).isEmpty();
            }

            assertThat(CurrentTenant.require()).isEqualTo(tenant);
        }
    }

    @Test
    void enteringATenantRestoresThePreviousOneAfterwards() {
        TenantId other = new TenantId(UUID.randomUUID());
        try (var _ = CurrentTenant.enter(tenant)) {
            try (var _ = CurrentTenant.enter(other)) {
                assertThat(CurrentTenant.require()).isEqualTo(other);
            }

            assertThat(CurrentTenant.require()).isEqualTo(tenant);
        }
    }
}
