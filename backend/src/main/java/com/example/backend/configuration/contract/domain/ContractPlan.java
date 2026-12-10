package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import org.jspecify.annotations.Nullable;

public record ContractPlan(
        ServicePlanId id,
        String name,
        String description,
        @Nullable AvailabilityTarget availabilityTarget) {}
