package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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

    private final SupportDeskAdministration supportDesks;
    private final ServiceRequests requests;
    private final RequestChanges changes;
    private final StatusChanges statusChanges;
    private final ApplicationEventPublisher events;

    public RequestRaising(
            SupportDeskAdministration supportDesks,
            ServiceRequests requests,
            RequestChanges changes,
            StatusChanges statusChanges,
            ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.requests = requests;
        this.changes = changes;
        this.statusChanges = statusChanges;
        this.events = events;
    }

    @StaffOnly
    @Transactional
    public ServiceRequest raise(
            User actor,
            SupportDeskKey supportDesk,
            RequestTypeId typeId,
            String summary,
            String details,
            Priority priority) {
        RequestType type = supportDesks.getRequestType(supportDesk, typeId);
        ServiceRequest opened = requests.open(
                supportDesks.getSupportDesk(supportDesk),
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
