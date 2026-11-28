package com.example.backend.request.application;

import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.WorkflowStatus;
import com.example.backend.shared.domain.ConflictException;
import org.springframework.stereotype.Component;

@Component
class StatusChanges {

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final ApprovalSteps approvalSteps;

    StatusChanges(ServiceRequests requests, RequestHistory history, ApprovalSteps approvalSteps) {
        this.requests = requests;
        this.history = history;
        this.approvalSteps = approvalSteps;
    }

    void move(ServiceRequest request, Participant actor, WorkflowStatus to) {
        if (!requests.changeStatus(request.id(), request.status().id(), to.id())) {
            throw new ConflictException("request " + request.key().value() + " was changed by someone else");
        }
        history.record(
                request,
                actor,
                new ActivityChange.StatusChanged(request.status().label(), to.label()));
        approvalSteps.entered(request, to.id());
    }
}
