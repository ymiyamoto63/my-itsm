package com.example.backend.platform.project.web;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.project.domain.PortalAccess;
import com.example.backend.platform.project.domain.PortalAudience;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

record PortalAccessBody(
        @NotNull PortalAccess access,
        @NotNull List<UUID> customerIds,
        @NotNull List<UUID> organizationIds) {

    PortalAudience toAudience() {
        return new PortalAudience(
                access,
                customerIds.stream().map(UserId::new).collect(Collectors.toSet()),
                organizationIds.stream().map(OrganizationId::new).collect(Collectors.toSet()));
    }
}
