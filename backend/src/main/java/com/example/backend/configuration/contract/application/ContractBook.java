package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.contract.domain.Contract;
import com.example.backend.configuration.contract.domain.ContractChanged;
import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.contract.domain.ContractOption;
import com.example.backend.configuration.contract.domain.ContractParty;
import com.example.backend.configuration.contract.domain.ContractPeriod;
import com.example.backend.configuration.contract.domain.ContractTerms;
import com.example.backend.configuration.servicecatalog.application.CatalogEntries;
import com.example.backend.configuration.servicecatalog.application.ServiceOfferings;
import com.example.backend.configuration.servicecatalog.domain.ServiceOffering;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class ContractBook {

    private final Contracts contracts;
    private final CatalogEntries services;
    private final ServiceOfferings offerings;
    private final CustomerCompanies companies;
    private final Organizations organizations;
    private final ApplicationEventPublisher events;

    public ContractBook(
            Contracts contracts,
            CatalogEntries services,
            ServiceOfferings offerings,
            CustomerCompanies companies,
            Organizations organizations,
            ApplicationEventPublisher events) {
        this.contracts = contracts;
        this.services = services;
        this.offerings = offerings;
        this.companies = companies;
        this.organizations = organizations;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Contract> ofCompany(CustomerCompanyId company) {
        if (companies.findById(company).isEmpty()) {
            throw new NotFoundException("no customer company " + company.value());
        }
        return contracts.findByCompany(company);
    }

    @Transactional(readOnly = true)
    public List<Contract> ofService(ItServiceId service) {
        if (services.find(service).isEmpty()) {
            throw new NotFoundException("no service " + service.value());
        }
        return contracts.findByService(service);
    }

    @Transactional
    public Contract create(
            ItServiceId service,
            ContractParty.Kind party,
            UUID partyId,
            ContractPeriod period,
            @Nullable ServicePlanId plan,
            Set<ServiceOptionId> options,
            User actor) {
        if (services.find(service).isEmpty()) {
            throw new InvalidInputException("no service " + service.value());
        }
        ServiceOffering offering = offerings.of(service);
        ContractTerms terms =
                new ContractTerms(plan == null ? offering.plans().getFirst().id() : plan, options);
        offered(offering, terms);
        boolean known = switch (party) {
            case COMPANY -> companies.findById(new CustomerCompanyId(partyId)).isPresent();
            case ORGANIZATION ->
                organizations.findById(new OrganizationId(partyId)).isPresent();
        };
        if (!known) {
            throw new InvalidInputException("no " + party.name().toLowerCase(Locale.ROOT) + " " + partyId);
        }
        Contract created = existing(contracts.insert(service, party, partyId, period, terms));
        publish(
                actor,
                created,
                ContractChanged.Kind.CREATED,
                SettingChange.differences(
                        new SettingChange("contractPeriod", "", period.text()),
                        new SettingChange("plan", "", created.plan().name()),
                        new SettingChange("contractOptions", "", addedNames(created))));
        return created;
    }

    @Transactional
    public Contract changeTerms(ContractId id, ContractTerms terms, User actor) {
        Contract before = existing(id);
        offered(offerings.of(before.service()), terms);
        contracts.changeTerms(id, terms);
        Contract after = existing(id);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("plan", before.plan().name(), after.plan().name()),
                new SettingChange("contractOptions", addedNames(before), addedNames(after)));
        if (!changes.isEmpty()) {
            publish(actor, after, ContractChanged.Kind.CHANGED, changes);
        }
        return after;
    }

    private static void offered(ServiceOffering offering, ContractTerms terms) {
        if (offering.plans().stream().noneMatch(plan -> plan.id().equals(terms.plan()))) {
            throw new InvalidInputException("a contract chooses a plan of its service");
        }
        if (!offering.offers(terms.options())) {
            throw new InvalidInputException("a contract adds only options of its service");
        }
    }

    private static String addedNames(Contract contract) {
        return contract.options().stream()
                .filter(ContractOption::added)
                .map(ContractOption::name)
                .collect(Collectors.joining("、"));
    }

    @Transactional
    public Contract changePeriod(ContractId id, ContractPeriod period, User actor) {
        Contract before = existing(id);
        contracts.changePeriod(id, period);
        Contract after = existing(id);
        if (!before.period().equals(period)) {
            publish(
                    actor,
                    after,
                    ContractChanged.Kind.CHANGED,
                    List.of(new SettingChange("contractPeriod", before.period().text(), period.text())));
        }
        return after;
    }

    @Transactional
    public void delete(ContractId id, User actor) {
        Contract contract = existing(id);
        contracts.delete(id);
        publish(
                actor,
                contract,
                ContractChanged.Kind.DELETED,
                List.of(new SettingChange("contractPeriod", contract.period().text(), "")));
    }

    private void publish(User actor, Contract contract, ContractChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new ContractChanged(actor, contract.subject(), kind, changes));
    }

    private Contract existing(ContractId id) {
        return contracts.find(id).orElseThrow(() -> new NotFoundException("no contract " + id.value()));
    }
}
