package com.example.backend.configuration.contract.domain;

import com.example.backend.configuration.servicecatalog.domain.ItServiceId;

public record Contract(
        ContractId id, ItServiceId service, String serviceName, ContractParty party, ContractPeriod period) {

    public String subject() {
        return serviceName + " / " + party.name();
    }
}
