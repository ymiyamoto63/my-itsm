package com.example.backend.platform.workflow.application;

import com.example.backend.platform.project.domain.ProjectCreated;
import com.example.backend.platform.workflow.domain.WorkflowDraft;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardWorkflow {

    private final ProjectWorkflows workflows;

    StandardWorkflow(ProjectWorkflows workflows) {
        this.workflows = workflows;
    }

    @EventListener
    void give(ProjectCreated event) {
        workflows.save(event.project().id(), WorkflowDraft.standard());
    }
}
