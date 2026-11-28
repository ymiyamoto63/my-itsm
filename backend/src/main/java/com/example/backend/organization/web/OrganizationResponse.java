package com.example.backend.organization.web;

import com.example.backend.organization.domain.Organization;
import java.util.UUID;

record OrganizationResponse(UUID id, String name) {

    static OrganizationResponse of(Organization organization) {
        return new OrganizationResponse(organization.id().value(), organization.name());
    }
}
