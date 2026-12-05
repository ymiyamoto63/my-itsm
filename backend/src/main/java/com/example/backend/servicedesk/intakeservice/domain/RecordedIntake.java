package com.example.backend.servicedesk.intakeservice.domain;

import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import org.jspecify.annotations.Nullable;

public record RecordedIntake(
        ItServiceId service,
        @Nullable ContractId contract,
        @Nullable String plan) {}
