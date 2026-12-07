package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EntitlementTest {

    private static final UserId USER = new UserId(UUID.randomUUID());
    private static final ItServiceId NET = new ItServiceId(UUID.randomUUID());
    private static final ItServiceId CLOUD = new ItServiceId(UUID.randomUUID());
    private static final OrganizationId SITE = new OrganizationId(UUID.randomUUID());
    private static final CustomerCompanyId COMPANY = new CustomerCompanyId(UUID.randomUUID());
    private static final LocalDate END = LocalDate.of(2027, 3, 31);

    @Test
    void staffReadPublicAndStaffArticles() {
        assertThat(Entitlement.ofStaff(USER))
                .extracting(Entitlement::key)
                .containsExactlyInAnyOrder(AudienceKey.PUBLIC, AudienceKey.STAFF);
    }

    @Test
    void customersGetTheServicesTheyUseAndTheirAdmittedOrganizationsAndCompanies() {
        CustomerScopeId site = new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, SITE.value());
        CustomerScopeId company = new CustomerScopeId(CustomerScope.Kind.COMPANY, COMPANY.value());
        var entitlements = Entitlement.ofCustomer(
                USER,
                Map.of(NET, Optional.of(END), CLOUD, Optional.empty()),
                new Memberships(Set.of(SITE), Set.of(COMPANY)),
                (itService, customer) -> itService.equals(NET) ? customer.equals(site) : customer.equals(company));

        assertThat(entitlements)
                .containsExactlyInAnyOrder(
                        new Entitlement(USER, AudienceKey.PUBLIC, null),
                        new Entitlement(USER, AudienceKey.service(NET), END),
                        new Entitlement(USER, AudienceKey.customer(NET, site), END),
                        new Entitlement(USER, AudienceKey.service(CLOUD), null),
                        new Entitlement(USER, AudienceKey.customer(CLOUD, company), null));
    }

    @Test
    void customersWithoutAServiceReadOnlyPublicArticles() {
        assertThat(Entitlement.ofCustomer(USER, Map.of(), new Memberships(Set.of(SITE), Set.of()), (s, c) -> true))
                .containsExactly(new Entitlement(USER, AudienceKey.PUBLIC, null));
    }
}
