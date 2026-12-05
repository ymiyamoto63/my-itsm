package com.example.backend.platform.workflow.application;

import com.example.backend.platform.supportdesk.domain.SupportDeskCreated;
import com.example.backend.platform.workflow.domain.WorkflowDraft;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class StandardWorkflow {

    private final SupportDeskWorkflows workflows;

    StandardWorkflow(SupportDeskWorkflows workflows) {
        this.workflows = workflows;
    }

    @EventListener
    void give(SupportDeskCreated event) {
        workflows.save(event.supportDesk().id(), WorkflowDraft.standard());
    }
}
