package com.example.backend.platform.project.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.Organization;
import java.util.List;

public record PortalAudienceMembers(PortalAccess access, List<User> customers, List<Organization> organizations) {

    public PortalAudienceMembers {
        customers = List.copyOf(customers);
        organizations = List.copyOf(organizations);
    }
}
