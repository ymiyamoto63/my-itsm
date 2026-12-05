package com.example.backend.platform.workflow.application;

import com.example.backend.platform.itservice.domain.ItServiceCreated;
import com.example.backend.platform.workflow.domain.WorkflowDraft;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardWorkflow {

    private final ItServiceWorkflows workflows;

    StandardWorkflow(ItServiceWorkflows workflows) {
        this.workflows = workflows;
    }

    @EventListener
    void give(ItServiceCreated event) {
        workflows.save(event.itService().id(), WorkflowDraft.standard());
    }
}
