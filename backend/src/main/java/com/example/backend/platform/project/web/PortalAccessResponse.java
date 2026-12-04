package com.example.backend.platform.project.web;

import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.PortalAudienceMembers;
import java.util.List;
import java.util.UUID;

record PortalAccessResponse(PortalAccess access, List<Customer> customers, List<Organization> organizations) {

    record Customer(UUID id, String displayName, String email) {}

    record Organization(UUID id, String name) {}

    static PortalAccessResponse of(PortalAudienceMembers members) {
        return new PortalAccessResponse(
                members.access(),
                members.customers().stream()
                        .map(user -> new Customer(
                                user.id().value(),
                                user.displayName(),
                                user.email().value()))
                        .toList(),
                members.organizations().stream()
                        .map(organization -> new Organization(organization.id().value(), organization.name()))
                        .toList());
    }
}
