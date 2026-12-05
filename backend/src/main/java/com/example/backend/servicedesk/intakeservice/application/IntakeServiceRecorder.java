package com.example.backend.servicedesk.intakeservice.application;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.contract.application.RequestTypeServices;
import com.example.backend.configuration.contract.domain.RequestTypeLink;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class IntakeServiceRecorder {

    private final IntakeServices intakes;
    private final RequestTypeServices typeServices;
    private final Contracts contracts;

    IntakeServiceRecorder(IntakeServices intakes, RequestTypeServices typeServices, Contracts contracts) {
        this.intakes = intakes;
        this.typeServices = typeServices;
        this.contracts = contracts;
    }

    @EventListener
    void record(RequestSubmitted event) {
        ServiceRequest request = event.request();
        RequestTypeId type = request.requestTypeId();
        if (type == null) {
            return;
        }
        typeServices
                .linkOf(type)
                .map(RequestTypeLink::service)
                .ifPresent(service -> intakes.record(
                        request.id(),
                        service,
                        contracts
                                .findGoverning(request.reporter().id(), service)
                                .orElse(null)));
    }
}
