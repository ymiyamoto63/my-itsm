package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.workflow.application.SupportDeskWorkflows;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ReporterReplies {

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final StatusChanges statusChanges;
    private final SupportDeskWorkflows workflows;

    ReporterReplies(
            ServiceRequests requests,
            RequestHistory history,
            StatusChanges statusChanges,
            SupportDeskWorkflows workflows) {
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
            WorkflowStatus next = workflows.find(request.key().supportDesk()).initialStatus();
            statusChanges.move(request, actor, next);
        } else {
            requests.touch(request.id());
        }
        return reply;
    }
}
