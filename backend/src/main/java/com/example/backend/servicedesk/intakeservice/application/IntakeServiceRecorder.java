package com.example.backend.servicedesk.intakeservice.application;

import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class IntakeServiceRecorder {

    private final IntakeServices intakes;

    IntakeServiceRecorder(IntakeServices intakes) {
        this.intakes = intakes;
    }

    @EventListener
    void record(RequestSubmitted event) {
        RequestTypeId type = event.request().requestTypeId();
        if (type != null) {
            intakes.record(event.request().id(), type);
        }
    }
}
