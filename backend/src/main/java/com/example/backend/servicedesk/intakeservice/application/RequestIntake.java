package com.example.backend.servicedesk.intakeservice.application;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.servicecatalog.application.ItServices;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.servicedesk.intakeservice.domain.RecordedIntake;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestIntake {

    public record Intake(
            Optional<ItService> service,
            List<Contract> contracts,
            Optional<ContractId> appliedContract,
            Optional<String> plan) {}

    private final RequestChanges changes;
    private final IntakeServices intakes;
    private final ItServices services;
    private final Contracts contracts;

    public RequestIntake(RequestChanges changes, IntakeServices intakes, ItServices services, Contracts contracts) {
        this.changes = changes;
        this.intakes = intakes;
        this.services = services;
        this.contracts = contracts;
    }

    @Transactional(readOnly = true)
    public Intake of(RequestKey key) {
        ServiceRequest request = changes.get(key);
        Optional<RecordedIntake> recorded = intakes.find(request.id());
        Optional<ItService> service = recorded.map(RecordedIntake::service).flatMap(services::find);
        return new Intake(
                service,
                service.map(found -> contracts.findApplyingTo(request.reporter().id(), found.id()))
                        .orElse(List.of()),
                recorded.map(RecordedIntake::contract),
                recorded.map(RecordedIntake::plan));
    }
}
