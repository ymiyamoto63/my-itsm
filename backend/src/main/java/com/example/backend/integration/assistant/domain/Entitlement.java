package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

public record Entitlement(
        UserId endUser, AudienceKey key, @Nullable LocalDate validTo) {

    public static List<Entitlement> ofStaff(UserId staff) {
        return List.of(
                new Entitlement(staff, AudienceKey.PUBLIC, null), new Entitlement(staff, AudienceKey.STAFF, null));
    }

    public static List<Entitlement> ofCustomer(
            UserId customer,
            Map<ItServiceId, Optional<LocalDate>> admittedUntil,
            Memberships memberships,
            BiPredicate<ItServiceId, CustomerScopeId> admits) {
        List<Entitlement> entitlements = new ArrayList<>();
        entitlements.add(new Entitlement(customer, AudienceKey.PUBLIC, null));
        admittedUntil.forEach((itService, until) -> {
            LocalDate validTo = until.orElse(null);
            entitlements.add(new Entitlement(customer, AudienceKey.service(itService), validTo));
            Stream.concat(
                            memberships.organizations().stream()
                                    .map(organization ->
                                            new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, organization.value())),
                            memberships.companies().stream()
                                    .map(company -> new CustomerScopeId(CustomerScope.Kind.COMPANY, company.value())))
                    .filter(scope -> admits.test(itService, scope))
                    .forEach(scope -> entitlements.add(
                            new Entitlement(customer, AudienceKey.customer(itService, scope), validTo)));
        });
        return List.copyOf(entitlements);
    }

    public boolean sameGrantAs(Entitlement other) {
        return endUser.equals(other.endUser) && key.equals(other.key);
    }
}
