package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.shared.application.SignedIn;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class CustomerOrganizations {

    private final Organizations organizations;
    private final CustomerCompanies companies;

    public CustomerOrganizations(Organizations organizations, CustomerCompanies companies) {
        this.organizations = organizations;
        this.companies = companies;
    }

    @Transactional(readOnly = true)
    public List<Organization> mine(User viewer) {
        return organizations.findByMember(viewer.id());
    }

    @Transactional(readOnly = true)
    public List<CustomerCompany> myCompanies(User viewer) {
        return companies.findByMember(viewer.id());
    }
}
