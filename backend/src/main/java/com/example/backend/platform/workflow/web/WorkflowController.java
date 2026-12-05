package com.example.backend.platform.workflow.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.application.Workflows;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WorkflowController {

    private final Workflows workflows;

    WorkflowController(Workflows workflows) {
        this.workflows = workflows;
    }

    @GetMapping("/api/support-desks/{key}/workflow")
    WorkflowBody workflow(@PathVariable String key) {
        return WorkflowBody.of(workflows.get(new SupportDeskKey(key)));
    }

    @PutMapping("/api/support-desks/{key}/workflow")
    WorkflowBody update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody WorkflowBody body) {
        return WorkflowBody.of(workflows.update(new SupportDeskKey(key), body.toDraft(), signedIn.user()));
    }
}
