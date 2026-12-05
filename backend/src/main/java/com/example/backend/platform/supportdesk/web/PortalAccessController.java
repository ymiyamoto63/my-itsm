package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.application.PortalAudienceAdministration;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support-desks/{key}/portal-access")
class PortalAccessController {

    private final PortalAudienceAdministration administration;

    PortalAccessController(PortalAudienceAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    PortalAccessResponse get(@PathVariable String key) {
        return new PortalAccessResponse(administration.get(new SupportDeskKey(key)));
    }

    @PutMapping
    PortalAccessResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PortalAccessBody body) {
        return new PortalAccessResponse(administration.update(new SupportDeskKey(key), body.access(), signedIn.user()));
    }
}
