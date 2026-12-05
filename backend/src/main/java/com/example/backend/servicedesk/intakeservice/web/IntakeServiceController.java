package com.example.backend.servicedesk.intakeservice.web;

import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.contract.domain.ContractOption;
import com.example.backend.configuration.contract.domain.ContractParty;
import com.example.backend.servicedesk.intakeservice.application.RequestIntake;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class IntakeServiceController {

    record ServiceRef(UUID id, String name) {}

    record PartyRef(ContractParty.Kind kind, String name) {}

    record ContractResponse(
            PartyRef party,
            LocalDate startsOn,
            @Nullable LocalDate endsOn,
            String plan,
            List<String> options,
            boolean applied) {

        static ContractResponse of(Contract contract, Optional<ContractId> applied) {
            return new ContractResponse(
                    new PartyRef(contract.party().kind(), contract.party().name()),
                    contract.period().startsOn(),
                    contract.period().endsOn(),
                    contract.plan().name(),
                    contract.options().stream().map(ContractOption::name).toList(),
                    applied.filter(contract.id()::equals).isPresent());
        }
    }

    record IntakeResponse(
            @Nullable ServiceRef service,
            List<ContractResponse> contracts,
            @Nullable String appliedPlan) {}

    private final RequestIntake intake;

    IntakeServiceController(RequestIntake intake) {
        this.intake = intake;
    }

    @GetMapping("/api/requests/{key}/intake")
    IntakeResponse of(@PathVariable String key) {
        RequestIntake.Intake found = intake.of(RequestKey.parse(key));
        return new IntakeResponse(
                found.service()
                        .map(service -> new ServiceRef(
                                service.id().value(), service.draft().name()))
                        .orElse(null),
                found.contracts().stream()
                        .map(contract -> ContractResponse.of(contract, found.appliedContract()))
                        .toList(),
                found.plan().orElse(null));
    }
}
