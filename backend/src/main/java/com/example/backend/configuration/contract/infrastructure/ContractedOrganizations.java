package com.example.backend.configuration.contract.infrastructure;

import com.example.backend.configuration.contract.application.Contracts;
import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.servicecatalog.application.CatalogEntries;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.ServedOrganizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class ContractedOrganizations implements ServedOrganizations {

    private final CatalogEntries services;
    private final ItServiceStewards stewards;
    private final Contracts contracts;
    private final CustomerCompanies companies;
    private final Clock clock;

    ContractedOrganizations(
            CatalogEntries services,
            ItServiceStewards stewards,
            Contracts contracts,
            CustomerCompanies companies,
            Clock clock) {
        this.services = services;
        this.stewards = stewards;
        this.contracts = contracts;
        this.companies = companies;
        this.clock = clock;
    }

    @Override
    public Set<OrganizationId> servedBy(User staff) {
        LocalDate today =
                LocalDate.now(clock.withZone(BusinessCalendar.standard().zone()));
        Set<OrganizationId> served = new HashSet<>();
        services.findAll().stream()
                .filter(entry -> stewards.manages(staff, entry.key()))
                .flatMap(entry -> contracts.findByService(entry.id()).stream())
                .filter(contract -> contract.period().overlaps(today, LocalDate.MAX))
                .map(Contract::party)
                .forEach(party -> {
                    if (party.kind() == CustomerScope.Kind.ORGANIZATION) {
                        served.add(new OrganizationId(party.id()));
                    } else {
                        companies.findById(new CustomerCompanyId(party.id())).stream()
                                .flatMap(company -> company.organizations().stream())
                                .map(Organization::id)
                                .forEach(served::add);
                    }
                });
        return served;
    }
}
