package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyChanged;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerCompanyName;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class CustomerCompanyAdministration {

    private final CustomerCompanies companies;
    private final ApplicationEventPublisher events;

    public CustomerCompanyAdministration(CustomerCompanies companies, ApplicationEventPublisher events) {
        this.companies = companies;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<CustomerCompany> list() {
        return companies.findAll();
    }

    @Transactional
    public CustomerCompany create(CustomerCompanyName name, User actor) {
        CustomerCompany created = companies.insert(name);
        publish(actor, created.name(), CustomerCompanyChanged.Kind.CREATED, List.of());
        return created;
    }

    @Transactional
    public CustomerCompany rename(CustomerCompanyId id, CustomerCompanyName name, User actor) {
        CustomerCompany before = get(id);
        companies.rename(id, name);
        if (!before.name().equals(name.value())) {
            publish(
                    actor,
                    name.value(),
                    CustomerCompanyChanged.Kind.RENAMED,
                    List.of(new SettingChange("name", before.name(), name.value())));
        }
        return new CustomerCompany(id, name.value(), before.organizations());
    }

    @Transactional
    public void delete(CustomerCompanyId id, User actor) {
        CustomerCompany company = get(id);
        if (!company.organizations().isEmpty()) {
            throw new ConflictException("customer company " + company.name() + " still has organizations");
        }
        companies.delete(id);
        publish(actor, company.name(), CustomerCompanyChanged.Kind.DELETED, List.of());
    }

    private void publish(User actor, String company, CustomerCompanyChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new CustomerCompanyChanged(actor, company, kind, changes));
    }

    private CustomerCompany get(CustomerCompanyId id) {
        return companies.findById(id).orElseThrow(() -> new NotFoundException("no customer company " + id.value()));
    }
}
