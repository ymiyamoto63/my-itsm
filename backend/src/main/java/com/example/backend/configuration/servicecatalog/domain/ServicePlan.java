package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.itservice.domain.ItServiceId;

public record ServicePlan(ServicePlanId id, ItServiceId service, ServicePlanDraft draft) {}
