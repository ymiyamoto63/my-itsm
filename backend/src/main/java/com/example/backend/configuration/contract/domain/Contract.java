package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record Contract(
        ContractId id,
        ItServiceId service,
        String serviceName,
        ContractParty party,
        ContractPeriod period,
        ContractPlan plan,
        List<ContractOption> options) {

    public Contract {
        options = List.copyOf(options);
    }

    public String subject() {
        return serviceName + " / " + party.name();
    }

    public Set<ServiceOptionId> addedOptions() {
        return options.stream()
                .filter(ContractOption::added)
                .map(ContractOption::id)
                .collect(Collectors.toSet());
    }

    public ContractTerms terms() {
        return new ContractTerms(plan.id(), addedOptions());
    }

    public Contract withOptions(List<ContractOption> effective) {
        return new Contract(id, service, serviceName, party, period, plan, effective);
    }
}
