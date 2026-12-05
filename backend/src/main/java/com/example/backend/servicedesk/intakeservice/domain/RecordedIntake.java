package com.example.backend.servicedesk.intakeservice.domain;

import com.example.backend.configuration.contract.domain.ContractId;
import org.jspecify.annotations.Nullable;

public record RecordedIntake(
        @Nullable ContractId contract, @Nullable String plan) {}
