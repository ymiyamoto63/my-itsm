package com.example.backend.request.application;

import com.example.backend.request.domain.ApprovalRequested;
import com.example.backend.request.domain.ApprovalStep;
import com.example.backend.request.domain.Approver;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.StatusId;
import java.util.List;
import java.util.Optional;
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

    Optional<StatusId> entered(ServiceRequest request, StatusId status) {
        approvals.close(request.id());
        Optional<ApprovalStep> found = workflows.find(request.key().project()).approvalAt(status);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        ApprovalStep step = found.get();
        if (!step.scope().covers(request)) {
            return Optional.of(step.approved());
        }
        List<Participant> approvers =
                step.approvers().stream().map(Approver::participant).toList();
        approvals.open(request.id(), status, step);
        events.publishEvent(new ApprovalRequested(request, approvers));
        return Optional.empty();
    }
}
