package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.workflow.application.SupportDeskWorkflows;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.ConflictException;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class StatusChanges {

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final ApprovalSteps approvalSteps;
    private final SupportDeskWorkflows workflows;

    StatusChanges(
            ServiceRequests requests,
            RequestHistory history,
            ApprovalSteps approvalSteps,
            SupportDeskWorkflows workflows) {
        this.requests = requests;
        this.history = history;
        this.approvalSteps = approvalSteps;
        this.workflows = workflows;
    }

    public void arrived(ServiceRequest request, Actor actor) {
        passThrough(
                request, actor, approvalSteps.entered(request, request.status().id()));
    }

    public void move(ServiceRequest request, Actor actor, WorkflowStatus to) {
        passThrough(request, actor, moveOnce(request, actor, to));
    }

    private Optional<StatusId> moveOnce(ServiceRequest request, Actor actor, WorkflowStatus to) {
        if (!requests.changeStatus(request.id(), request.status().id(), to.id())) {
            throw new ConflictException("request " + request.key().value() + " was changed by someone else");
        }
        history.record(
                request,
                actor,
                new ActivityChange.StatusChanged(request.status().label(), to.label()));
        return approvalSteps.entered(request, to.id());
    }

    private void passThrough(ServiceRequest request, Actor actor, Optional<StatusId> first) {
        Set<StatusId> passed = new HashSet<>();
        Optional<StatusId> next = first;
        while (next.isPresent() && passed.add(next.get())) {
            ServiceRequest arrived = requests.findByKey(request.key()).orElseThrow();
            next = moveOnce(
                    arrived, actor, workflows.find(request.key().supportDesk()).status(next.get()));
        }
    }
}
