package com.example.backend.project.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.organization.domain.OrganizationId;
import java.util.Set;

public record PortalAudience(PortalAccess access, Set<UserId> customers, Set<OrganizationId> organizations) {

    public static final PortalAudience EVERYONE = new PortalAudience(PortalAccess.EVERYONE, Set.of(), Set.of());

    public PortalAudience {
        customers = Set.copyOf(customers);
        organizations = Set.copyOf(organizations);
    }

    public boolean admitsOrganization(OrganizationId organization) {
        return access == PortalAccess.EVERYONE || organizations.contains(organization);
    }
}
