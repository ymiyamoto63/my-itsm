package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerCompanyName;
import com.example.backend.platform.organization.domain.OrganizationId;
import java.util.List;
import java.util.Optional;

public interface CustomerCompanies {

    List<CustomerCompany> findAll();

    List<CustomerCompany> findByMember(UserId member);

    Optional<CustomerCompany> findById(CustomerCompanyId id);

    CustomerCompany findByOrganization(OrganizationId organization);

    CustomerCompany insert(CustomerCompanyName name);

    void rename(CustomerCompanyId id, CustomerCompanyName name);

    void delete(CustomerCompanyId id);
}
