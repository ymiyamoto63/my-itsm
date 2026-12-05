package com.example.backend.configuration.servicecatalog.domain;

public record ServicePlan(ServicePlanId id, ItServiceId service, ServicePlanDraft draft) {}
