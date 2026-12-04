package com.example.backend.platform.project.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.project.application.ProjectAgentAdministration;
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
@RequestMapping("/api/projects/{key}/agents")
class ProjectAgentController {

    private final ProjectAgentAdministration administration;

    ProjectAgentController(ProjectAgentAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    ProjectAgentsResponse get(@PathVariable String key) {
        return ProjectAgentsResponse.of(administration.get(new ProjectKey(key)));
    }

    @PutMapping
    ProjectAgentsResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ProjectAgentsBody body) {
        return ProjectAgentsResponse.of(administration.update(new ProjectKey(key), body.toAgents(), signedIn.user()));
    }
}
