package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.application.SupportDeskAgentAdministration;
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
@RequestMapping("/api/support-desks/{key}/agents")
class SupportDeskAgentController {

    private final SupportDeskAgentAdministration administration;

    SupportDeskAgentController(SupportDeskAgentAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    SupportDeskAgentsResponse get(@PathVariable String key) {
        return SupportDeskAgentsResponse.of(administration.get(new SupportDeskKey(key)));
    }

    @PutMapping
    SupportDeskAgentsResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody SupportDeskAgentsBody body) {
        return SupportDeskAgentsResponse.of(
                administration.update(new SupportDeskKey(key), body.toAgents(), signedIn.user()));
    }
}
