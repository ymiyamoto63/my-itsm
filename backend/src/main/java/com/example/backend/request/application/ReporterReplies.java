package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.Attachment;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.workflow.application.ProjectWorkflows;
import com.example.backend.workflow.domain.StatusCategory;
import com.example.backend.workflow.domain.WorkflowStatus;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ReporterReplies {

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final StatusChanges statusChanges;
    private final ProjectWorkflows workflows;

    ReporterReplies(
            ServiceRequests requests, RequestHistory history, StatusChanges statusChanges, ProjectWorkflows workflows) {
        this.requests = requests;
        this.history = history;
        this.statusChanges = statusChanges;
        this.workflows = workflows;
    }

    @CanIgnoreReturnValue
    public Activity reply(ServiceRequest request, User customer, String body, List<Attachment> attachments) {
        Actor actor = Actor.of(customer);
        Activity reply = history.record(request, actor, new ActivityChange.Commented(body, false, attachments));
        if (request.status().category() == StatusCategory.WAITING_FOR_CUSTOMER) {
            WorkflowStatus next = workflows.find(request.key().project()).initialStatus();
            statusChanges.move(request, actor, next);
        } else {
            requests.touch(request.id());
        }
        return reply;
    }
}
