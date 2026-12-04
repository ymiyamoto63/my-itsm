package com.example.backend.servicedesk.request.application;

import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityRecorded;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class RequestHistory {

    private final RequestActivities activities;
    private final ApplicationEventPublisher events;

    RequestHistory(RequestActivities activities, ApplicationEventPublisher events) {
        this.activities = activities;
        this.events = events;
    }

    @CanIgnoreReturnValue
    public Activity record(ServiceRequest request, Actor actor, ActivityChange change) {
        Activity activity = activities.record(request.id(), actor, change);
        events.publishEvent(new ActivityRecorded(request, activity));
        return activity;
    }
}
