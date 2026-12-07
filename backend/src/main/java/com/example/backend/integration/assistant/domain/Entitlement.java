package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import org.jspecify.annotations.Nullable;

public record Entitlement(
        UserId endUser, AudienceKey key, @Nullable LocalDate validTo) {

    public static List<Entitlement> ofStaff(UserId staff, Collection<DepartmentId> departments) {
        List<Entitlement> entitlements = new ArrayList<>();
        entitlements.add(new Entitlement(staff, AudienceKey.PUBLIC, null));
        departments.stream()
                .distinct()
                .forEach(department ->
                        entitlements.add(new Entitlement(staff, AudienceKey.department(department), null)));
        return List.copyOf(entitlements);
    }

    public static List<Entitlement> ofCustomer(
            UserId customer,
            Map<ItServiceId, Optional<LocalDate>> contractedUntil,
            Set<ItServiceId> openToEveryone,
            Memberships memberships,
            Collection<NamedAudience> named,
            BiPredicate<ItServiceId, CustomerScopeId> admits) {
        List<Entitlement> entitlements = new ArrayList<>();
        entitlements.add(new Entitlement(customer, AudienceKey.PUBLIC, null));
        entitlements.add(new Entitlement(customer, AudienceKey.CUSTOMERS, null));
        contractedUntil.forEach((itService, until) ->
                entitlements.add(new Entitlement(customer, AudienceKey.service(itService), until.orElse(null))));
        named.stream()
                .filter(audience -> memberships.include(audience.customer()))
                .forEach(audience -> {
                    if (openToEveryone.contains(audience.itService())) {
                        entitlements.add(new Entitlement(customer, audience.key(), null));
                    } else if (contractedUntil.containsKey(audience.itService())
                            && admits.test(audience.itService(), audience.customer())) {
                        entitlements.add(new Entitlement(
                                customer,
                                audience.key(),
                                contractedUntil.get(audience.itService()).orElse(null)));
                    }
                });
        return List.copyOf(entitlements);
    }

    public boolean sameGrantAs(Entitlement other) {
        return endUser.equals(other.endUser) && key.equals(other.key);
    }
}
