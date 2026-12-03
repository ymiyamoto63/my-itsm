package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestSubmitted;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestRaising {

    private final ProjectAdministration projects;
    private final ServiceRequests requests;
    private final RequestChanges changes;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;

    public RequestRaising(
            ProjectAdministration projects,
            ServiceRequests requests,
            RequestChanges changes,
            StatusChanges statusChanges,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.requests = requests;
        this.changes = changes;
        this.statusChanges = statusChanges;
        this.events = events;
    }

    @StaffOnly
    @Transactional
    public ServiceRequest raise(
            User actor,
            ServiceAccountId serviceAccount,
            ProjectKey project,
            RequestTypeId typeId,
            String summary,
            String details,
            Priority priority) {
        RequestType type = projects.getRequestType(project, typeId);
        ServiceRequest opened = requests.open(
                projects.getProject(project),
                type,
                new RequestContent(summary, details, List.of()),
                actor.id(),
                null,
                serviceAccount);
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(actor));
        changes.changePriority(opened.key(), Actor.of(actor), priority);
        return changes.get(opened.key());
    }
}
