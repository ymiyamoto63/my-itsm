package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import java.util.List;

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

    public Contract withOptions(List<ContractOption> effective) {
        return new Contract(id, service, serviceName, party, period, plan, effective);
    }
}
