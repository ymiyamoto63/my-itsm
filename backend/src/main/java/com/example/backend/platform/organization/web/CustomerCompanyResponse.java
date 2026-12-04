package com.example.backend.platform.organization.web;

import com.example.backend.platform.organization.domain.CustomerCompany;
import java.util.List;
import java.util.UUID;

record CustomerCompanyResponse(UUID id, String name, List<OrganizationResponse> organizations) {

    static CustomerCompanyResponse of(CustomerCompany company) {
        return new CustomerCompanyResponse(
                company.id().value(),
                company.name(),
                company.organizations().stream().map(OrganizationResponse::of).toList());
    }
}
