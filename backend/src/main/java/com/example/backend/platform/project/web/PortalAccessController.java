package com.example.backend.platform.project.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.project.application.PortalAudienceAdministration;
import com.example.backend.platform.project.domain.ProjectKey;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{key}/portal-access")
class PortalAccessController {

    private final PortalAudienceAdministration administration;

    PortalAccessController(PortalAudienceAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    PortalAccessResponse get(@PathVariable String key) {
        return PortalAccessResponse.of(administration.get(new ProjectKey(key)));
    }

    @PutMapping
    PortalAccessResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PortalAccessBody body) {
        return PortalAccessResponse.of(administration.update(new ProjectKey(key), body.toAudience(), signedIn.user()));
    }
}
