package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.Reader;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class Readers {

    private final PortalAudiences audiences;
    private final Organizations organizations;
    private final CustomerCompanies companies;

    Readers(PortalAudiences audiences, Organizations organizations, CustomerCompanies companies) {
        this.audiences = audiences;
        this.organizations = organizations;
        this.companies = companies;
    }

    public Reader of(User viewer, ItServiceId itService) {
        if (viewer.role().isStaff()) {
            return new Reader(true, true, customer -> true);
        }
        boolean usesService = audiences.admitting(viewer.id()).contains(itService);
        Memberships memberships = organizations.membershipsOf(viewer.id());
        return new Reader(false, usesService, customer -> memberships.include(customer) && admits(itService, customer));
    }

    public void checkContracted(ItServiceId itService, List<CustomerScopeId> customers) {
        for (CustomerScopeId customer : customers) {
            if (!exists(customer) || !admits(itService, customer)) {
                throw new InvalidInputException("customer " + customer.id() + " has no contract for the service");
            }
        }
    }

    private boolean exists(CustomerScopeId customer) {
        return switch (customer.kind()) {
            case ORGANIZATION ->
                organizations.findById(new OrganizationId(customer.id())).isPresent();
            case COMPANY ->
                companies.findById(new CustomerCompanyId(customer.id())).isPresent();
        };
    }

    private boolean admits(ItServiceId itService, CustomerScopeId customer) {
        return switch (customer.kind()) {
            case ORGANIZATION -> audiences.admitsOrganization(itService, new OrganizationId(customer.id()));
            case COMPANY -> audiences.admitsCompany(itService, new CustomerCompanyId(customer.id()));
        };
    }
}
