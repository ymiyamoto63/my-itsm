package com.example.backend.platform.itservice.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.Organization;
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

    private final ItServiceReach reach;

    OrganizationReachController(ItServiceReach reach) {
        this.reach = reach;
    }

    @GetMapping("/api/organizations")
    List<OrganizationRef> served(@AuthenticationPrincipal SignedInUser signedIn) {
        return reach.organizationsOf(signedIn.user()).stream()
                .map(OrganizationRef::of)
                .toList();
    }

    @GetMapping("/api/customer-scopes")
    List<CustomerScope> customerScopes(@AuthenticationPrincipal SignedInUser signedIn) {
        return reach.customerScopesOf(signedIn.user());
    }

    @GetMapping("/api/services/{key}/sharing-targets")
    List<CustomerScope> sharable(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return reach.sharableBy(signedIn.user(), new ItServiceKey(key));
    }
}
