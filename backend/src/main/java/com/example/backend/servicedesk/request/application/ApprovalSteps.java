package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.supportdesk.application.RequestTypes;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.workflow.application.SupportDeskWorkflows;
import com.example.backend.platform.workflow.domain.ApprovalStep;
import com.example.backend.platform.workflow.domain.Approver;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.domain.ApprovalRequested;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
class ApprovalSteps {

    private final SupportDeskWorkflows workflows;
    private final RequestApprovals approvals;
    private final RequestTypes requestTypes;
    private final ApplicationEventPublisher events;

    ApprovalSteps(
            SupportDeskWorkflows workflows,
            RequestApprovals approvals,
            RequestTypes requestTypes,
            ApplicationEventPublisher events) {
        this.workflows = workflows;
        this.approvals = approvals;
        this.requestTypes = requestTypes;
        this.events = events;
    }

    private boolean isStandardChange(ServiceRequest request) {
        RequestTypeId type = request.requestTypeId();
        return type != null && requestTypes.isStandardChange(type);
    }

    Optional<StatusId> entered(ServiceRequest request, StatusId status) {
        approvals.close(request.id());
        Optional<ApprovalStep> found =
                workflows.find(request.key().supportDesk()).approvalAt(status);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        ApprovalStep step = found.get();
        if (!request.fallsUnder(step.scope()) || isStandardChange(request)) {
            return Optional.of(step.approved());
        }
        List<Participant> approvers =
                step.approvers().stream().map(Approver::participant).toList();
        approvals.open(request.id(), status, step);
        events.publishEvent(new ApprovalRequested(request, approvers));
        return Optional.empty();
    }
}
