package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.util.Set;

public interface ServedOrganizations {

    Set<OrganizationId> servedBy(User staff);
}
