package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;

public record ContractPlan(ServicePlanId id, String name, String description) {}
