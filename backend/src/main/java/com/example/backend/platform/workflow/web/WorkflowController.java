package com.example.backend.platform.workflow.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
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

    @GetMapping("/api/services/{key}/workflow")
    WorkflowBody workflow(@PathVariable String key) {
        return WorkflowBody.of(workflows.get(new ItServiceKey(key)));
    }

    @PutMapping("/api/services/{key}/workflow")
    WorkflowBody update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody WorkflowBody body) {
        return WorkflowBody.of(workflows.update(new ItServiceKey(key), body.toDraft(), signedIn.user()));
    }
}
