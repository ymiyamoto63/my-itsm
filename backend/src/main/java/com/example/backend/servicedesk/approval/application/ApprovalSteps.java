package com.example.backend.servicedesk.approval.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.RequestTypes;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.platform.workflow.domain.ApprovalScope;
import com.example.backend.platform.workflow.domain.ApprovalStep;
import com.example.backend.platform.workflow.domain.Approver;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.application.ApprovalGate;
import com.example.backend.servicedesk.request.application.ChangeRisks;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.ApprovalRequested;
import com.example.backend.servicedesk.request.domain.PendingApproval;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
class ApprovalSteps implements ApprovalGate {

    private final ItServiceWorkflows workflows;
    private final RequestApprovals approvals;
    private final ServiceRequests requests;
    private final RequestTypes requestTypes;
    private final ChangeRisks risks;
    private final ApplicationEventPublisher events;

    ApprovalSteps(
            ItServiceWorkflows workflows,
            RequestApprovals approvals,
            ServiceRequests requests,
            RequestTypes requestTypes,
            ChangeRisks risks,
            ApplicationEventPublisher events) {
        this.workflows = workflows;
        this.approvals = approvals;
        this.requests = requests;
        this.requestTypes = requestTypes;
        this.risks = risks;
        this.events = events;
    }

    private boolean isStandardChange(ServiceRequest request) {
        RequestTypeId type = request.requestTypeId();
        return type != null && requestTypes.isStandardChange(type);
    }

    private boolean fallsUnder(ServiceRequest request, ApprovalScope scope) {
        return switch (scope) {
            case EVERY_REQUEST -> true;
            case HIGH_RISK_CHANGES -> request.workCategory() == WorkCategory.CHANGE && risks.isHighRisk(request.id());
        };
    }

    @Override
    public Optional<StatusId> entered(ServiceRequest request, StatusId status) {
        approvals.close(request.id());
        Optional<ApprovalStep> found = workflows.find(request.key().itService()).approvalAt(status);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        ApprovalStep step = found.get();
        if (!fallsUnder(request, step.scope()) || isStandardChange(request)) {
            return Optional.of(step.approved());
        }
        approvals.open(request.id(), status, step);
        Set<UserId> deciding =
                opened(request).approvers().stream().map(Participant::id).collect(Collectors.toUnmodifiableSet());
        List<Participant> approvers = step.approvers().stream()
                .map(Approver::participant)
                .filter(approver -> deciding.contains(approver.id()))
                .toList();
        events.publishEvent(new ApprovalRequested(request, approvers));
        return Optional.empty();
    }

    private PendingApproval opened(ServiceRequest request) {
        PendingApproval approval = requests.findById(request.id()).orElseThrow().approval();
        if (approval == null) {
            throw new IllegalStateException("the approval of " + request.key().value() + " was not opened");
        }
        return approval;
    }
}
