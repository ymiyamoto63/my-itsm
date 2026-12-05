package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.CatalogPlan;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlan;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanDraft;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import java.util.List;
import java.util.Optional;

public interface ServicePlans {

    List<ServicePlan> findByService(ItServiceId service);

    List<CatalogPlan> findAll();

    Optional<ServicePlan> find(ServicePlanId id);

    void insert(ItServiceId service, ServicePlanDraft draft);

    void update(ServicePlanId id, ServicePlanDraft draft);

    void delete(ServicePlanId id);

    void reorder(List<ServicePlanId> lowestFirst);
}
