package com.example.backend.request.application;

import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.domain.ConflictException;
import org.springframework.stereotype.Component;

@Component
class StatusChanges {

    private final ServiceRequests requests;
    private final RequestActivities activities;

    StatusChanges(ServiceRequests requests, RequestActivities activities) {
        this.requests = requests;
        this.activities = activities;
    }

    void move(ServiceRequest request, Participant actor, RequestStatus to) {
        if (!requests.changeStatus(request.id(), request.status(), to)) {
            throw new ConflictException("request " + request.key().value() + " was changed by someone else");
        }
        activities.record(request.id(), actor, new ActivityChange.StatusChanged(request.status(), to));
    }
}
