package com.example.backend.platform.project.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CustomerReachTest {

    private static final UserId SERVED = new UserId(UUID.randomUUID());
    private static final UserId OTHER = new UserId(UUID.randomUUID());
    private static final OrganizationId SERVED_ORGANIZATION = new OrganizationId(UUID.randomUUID());
    private static final OrganizationId OTHER_ORGANIZATION = new OrganizationId(UUID.randomUUID());

    @Test
    void aLimitedReachCoversOnlyItsCustomersAndOrganizations() {
        CustomerReach reach = new CustomerReach(false, Set.of(SERVED), Set.of(SERVED_ORGANIZATION));

        assertThat(reach.reaches(SERVED)).isTrue();
        assertThat(reach.reaches(OTHER)).isFalse();
        assertThat(reach.reachesOrganization(SERVED_ORGANIZATION)).isTrue();
        assertThat(reach.reachesOrganization(OTHER_ORGANIZATION)).isFalse();
    }

    @Test
    void everyoneCoversEveryCustomerAndOrganization() {
        assertThat(CustomerReach.EVERYONE.reaches(OTHER)).isTrue();
        assertThat(CustomerReach.EVERYONE.reachesOrganization(OTHER_ORGANIZATION))
                .isTrue();
    }

    @Test
    void anOpenPortalAdmitsEveryOrganizationAndAnInvitedOneOnlyItsOwn() {
        PortalAudience invited = new PortalAudience(PortalAccess.INVITED, Set.of(), Set.of(SERVED_ORGANIZATION));

        assertThat(invited.admitsOrganization(SERVED_ORGANIZATION)).isTrue();
        assertThat(invited.admitsOrganization(OTHER_ORGANIZATION)).isFalse();
        assertThat(PortalAudience.EVERYONE.admitsOrganization(OTHER_ORGANIZATION))
                .isTrue();
    }
}
