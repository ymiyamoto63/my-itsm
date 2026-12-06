package com.example.backend.platform.organization.domain;

import java.util.Set;

public record Memberships(Set<OrganizationId> organizations, Set<CustomerCompanyId> companies) {

    public static final Memberships NONE = new Memberships(Set.of(), Set.of());

    public Memberships {
        organizations = Set.copyOf(organizations);
        companies = Set.copyOf(companies);
    }

    public boolean include(CustomerScopeId target) {
        return switch (target.kind()) {
            case ORGANIZATION -> organizations.contains(new OrganizationId(target.id()));
            case COMPANY -> companies.contains(new CustomerCompanyId(target.id()));
        };
    }
}
