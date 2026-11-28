package com.example.backend.request.application;

import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.ActivityRecorded;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.ServiceRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
class RequestHistory {

    private final RequestActivities activities;
    private final ApplicationEventPublisher events;

    RequestHistory(RequestActivities activities, ApplicationEventPublisher events) {
        this.activities = activities;
        this.events = events;
    }

    Activity record(ServiceRequest request, Participant actor, ActivityChange change) {
        Activity activity = activities.record(request.id(), actor, change);
        events.publishEvent(new ActivityRecorded(request, activity));
        return activity;
    }
}
