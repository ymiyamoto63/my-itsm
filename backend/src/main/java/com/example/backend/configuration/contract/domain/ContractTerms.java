package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import java.util.Set;

public record ContractTerms(ServicePlanId plan, Set<ServiceOptionId> options) {

    public ContractTerms {
        options = Set.copyOf(options);
    }
}
