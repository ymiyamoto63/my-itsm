package com.example.backend.servicedesk.intakeservice.application;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.servicecatalog.application.ItServices;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class IntakeServiceRecorder {

    private final IntakeServices intakes;
    private final ItServices services;
    private final Contracts contracts;

    IntakeServiceRecorder(IntakeServices intakes, ItServices services, Contracts contracts) {
        this.intakes = intakes;
        this.services = services;
        this.contracts = contracts;
    }

    @EventListener
    void record(RequestSubmitted event) {
        ServiceRequest request = event.request();
        services.findByKey(request.key().supportDesk())
                .flatMap(service -> contracts.findGoverning(request.reporter().id(), service.id()))
                .ifPresent(contract -> intakes.record(request.id(), contract));
    }
}
