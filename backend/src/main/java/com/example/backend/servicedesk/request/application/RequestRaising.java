package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestRaising {

    private final ItServiceAdministration itServices;
    private final ServiceRequests requests;
    private final RequestChanges changes;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;

    public RequestRaising(
            ItServiceAdministration itServices,
            ServiceRequests requests,
            RequestChanges changes,
            StatusChanges statusChanges,
            ApplicationEventPublisher events) {
        this.itServices = itServices;
        this.requests = requests;
        this.changes = changes;
        this.statusChanges = statusChanges;
        this.events = events;
    }

    @StaffOnly
    @Transactional
    public ServiceRequest raise(
            User actor,
            ItServiceKey itService,
            RequestTypeId typeId,
            String summary,
            String details,
            Priority priority) {
        RequestType type = itServices.getRequestType(itService, typeId);
        ServiceRequest opened = requests.open(
                itServices.getItService(itService),
                type,
                new RequestContent(summary, details, List.of()),
                actor.id(),
                null);
        events.publishEvent(new RequestSubmitted(opened));
        statusChanges.arrived(opened, Actor.of(actor));
        changes.changePriority(opened.key(), Actor.of(actor), priority);
        return changes.get(opened.key());
    }
}
