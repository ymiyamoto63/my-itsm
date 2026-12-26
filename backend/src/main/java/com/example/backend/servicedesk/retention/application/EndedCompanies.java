package com.example.backend.servicedesk.retention.application;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class EndedCompanies {

    private final Contracts contracts;
    private final Purges purges;

    EndedCompanies(Contracts contracts, Purges purges) {
        this.contracts = contracts;
        this.purges = purges;
    }

    List<Map.Entry<CustomerCompanyId, String>> due(LocalDate contractsEndedBefore) {
        List<CustomerCompanyId> ended = contracts.companiesWhoseContractsAllEndedBefore(contractsEndedBefore);
        return ended.stream()
                .flatMap(company ->
                        purges.unheldCompanyWithData(company, ended).stream().map(name -> Map.entry(company, name)))
                .toList();
    }
}
