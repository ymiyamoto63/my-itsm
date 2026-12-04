package com.example.backend.platform.project.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.project.application.ProjectReach;
import com.example.backend.platform.project.domain.ProjectKey;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrganizationReachController {

    record OrganizationRef(UUID id, String name) {

        static OrganizationRef of(Organization organization) {
            return new OrganizationRef(organization.id().value(), organization.name());
        }
    }

    private final ProjectReach reach;

    OrganizationReachController(ProjectReach reach) {
        this.reach = reach;
    }

    @GetMapping("/api/organizations")
    List<OrganizationRef> served(@AuthenticationPrincipal SignedInUser signedIn) {
        return reach.organizationsOf(signedIn.user()).stream()
                .map(OrganizationRef::of)
                .toList();
    }

    @GetMapping("/api/projects/{key}/sharing-organizations")
    List<OrganizationRef> sharable(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return reach.sharableBy(signedIn.user(), new ProjectKey(key)).stream()
                .map(OrganizationRef::of)
                .toList();
    }
}
