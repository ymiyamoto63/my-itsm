package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class RequestOpening {

    private final ServiceRequests requests;
    private final RequestChanges changes;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;

    RequestOpening(
            ServiceRequests requests,
            RequestChanges changes,
            StatusChanges statusChanges,
            ApplicationEventPublisher events) {
        this.requests = requests;
        this.changes = changes;
        this.statusChanges = statusChanges;
        this.events = events;
    }

    public ServiceRequest open(
            User reporter, ItService itService, RequestType type, RequestContent content, Priority priority) {
        ServiceRequest opened = requests.open(itService, type, content, reporter.id(), null);
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(reporter));
        changes.changePriority(opened.key(), Actor.of(reporter), priority);
        return changes.get(opened.key());
    }
}
