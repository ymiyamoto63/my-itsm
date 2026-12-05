package com.example.backend.platform.supportdesk.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.util.Set;

public record CustomerReach(boolean everyone, Set<UserId> customers, Set<OrganizationId> organizations) {

    public static final CustomerReach EVERYONE = new CustomerReach(true, Set.of(), Set.of());

    public CustomerReach {
        customers = Set.copyOf(customers);
        organizations = Set.copyOf(organizations);
    }

    public boolean reaches(UserId customer) {
        return everyone || customers.contains(customer);
    }

    public boolean reachesOrganization(OrganizationId organization) {
        return everyone || organizations.contains(organization);
    }
}
