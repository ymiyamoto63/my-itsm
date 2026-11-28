package com.example.backend.request.application;

import com.example.backend.request.domain.ApprovalRequested;
import com.example.backend.request.domain.Approver;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.StatusId;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
class ApprovalSteps {

    private final ProjectWorkflows workflows;
    private final RequestApprovals approvals;
    private final ApplicationEventPublisher events;

    ApprovalSteps(ProjectWorkflows workflows, RequestApprovals approvals, ApplicationEventPublisher events) {
        this.workflows = workflows;
        this.approvals = approvals;
        this.events = events;
    }

    void entered(ServiceRequest request, StatusId status) {
        approvals.close(request.id());
        workflows.find(request.key().project()).approvalAt(status).ifPresent(step -> {
            List<Participant> approvers =
                    step.approvers().stream().map(Approver::participant).toList();
            approvals.open(request.id(), status, step);
            events.publishEvent(new ApprovalRequested(request, approvers));
        });
    }
}
