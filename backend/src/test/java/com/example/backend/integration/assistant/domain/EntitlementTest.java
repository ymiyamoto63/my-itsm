package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EntitlementTest {

    private static final UserId USER = new UserId(UUID.randomUUID());
    private static final ItServiceId NET = new ItServiceId(UUID.randomUUID());
    private static final ItServiceId CLOUD = new ItServiceId(UUID.randomUUID());
    private static final ItServiceId OPEN = new ItServiceId(UUID.randomUUID());
    private static final ItServiceId UNUSED = new ItServiceId(UUID.randomUUID());
    private static final OrganizationId SITE = new OrganizationId(UUID.randomUUID());
    private static final CustomerCompanyId COMPANY = new CustomerCompanyId(UUID.randomUUID());
    private static final LocalDate END = LocalDate.of(2027, 3, 31);

    @Test
    void staffReadPublicArticlesAndTheirDepartmentsArticlesAndSources() {
        DepartmentId network = new DepartmentId(UUID.randomUUID());
        assertThat(Entitlement.ofStaff(USER, List.of(network, network)))
                .extracting(Entitlement::key)
                .containsExactlyInAnyOrder(AudienceKey.PUBLIC, AudienceKey.department(network));
        assertThat(Entitlement.ofStaff(USER, List.of()))
                .extracting(Entitlement::key)
                .containsExactly(AudienceKey.PUBLIC);
    }

    @Test
    void customersGetTheServicesTheyContractAndTheAdmittedNamedAudiencesTheyBelongTo() {
        CustomerScopeId site = new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, SITE.value());
        CustomerScopeId company = new CustomerScopeId(CustomerScope.Kind.COMPANY, COMPANY.value());
        CustomerScopeId otherSite = new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, UUID.randomUUID());
        var entitlements = Entitlement.ofCustomer(
                USER,
                Map.of(NET, Optional.of(END), CLOUD, Optional.empty()),
                Set.of(OPEN),
                new Memberships(Set.of(SITE), Set.of(COMPANY)),
                List.of(
                        new NamedAudience(NET, site),
                        new NamedAudience(NET, company),
                        new NamedAudience(NET, otherSite),
                        new NamedAudience(CLOUD, company),
                        new NamedAudience(OPEN, site),
                        new NamedAudience(UNUSED, site)),
                (itService, customer) -> itService.equals(NET) ? customer.equals(site) : customer.equals(company));

        assertThat(entitlements)
                .containsExactlyInAnyOrder(
                        new Entitlement(USER, AudienceKey.PUBLIC, null),
                        new Entitlement(USER, AudienceKey.CUSTOMERS, null),
                        new Entitlement(USER, AudienceKey.service(NET), END),
                        new Entitlement(USER, AudienceKey.customer(NET, site), END),
                        new Entitlement(USER, AudienceKey.service(CLOUD), null),
                        new Entitlement(USER, AudienceKey.customer(CLOUD, company), null),
                        new Entitlement(USER, AudienceKey.customer(OPEN, site), null));
    }

    @Test
    void customersWithoutAServiceReadOnlyPublicArticlesAndThoseOfServicesOpenToEveryone() {
        assertThat(Entitlement.ofCustomer(
                        USER,
                        Map.of(),
                        Set.of(),
                        new Memberships(Set.of(SITE), Set.of()),
                        List.of(new NamedAudience(
                                NET, new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, SITE.value()))),
                        (s, c) -> true))
                .containsExactly(
                        new Entitlement(USER, AudienceKey.PUBLIC, null),
                        new Entitlement(USER, AudienceKey.CUSTOMERS, null));
    }
}
