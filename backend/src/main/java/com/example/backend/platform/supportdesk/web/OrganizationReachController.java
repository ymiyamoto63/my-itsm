package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.SharingTarget;
import com.example.backend.platform.supportdesk.application.SupportDeskReach;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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

    private final SupportDeskReach reach;

    OrganizationReachController(SupportDeskReach reach) {
        this.reach = reach;
    }

    @GetMapping("/api/organizations")
    List<OrganizationRef> served(@AuthenticationPrincipal SignedInUser signedIn) {
        return reach.organizationsOf(signedIn.user()).stream()
                .map(OrganizationRef::of)
                .toList();
    }

    @GetMapping("/api/support-desks/{key}/sharing-targets")
    List<SharingTarget> sharable(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return reach.sharableBy(signedIn.user(), new SupportDeskKey(key));
    }
}
