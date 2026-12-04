package com.example.backend.platform.organization.domain;

import java.util.List;

public record CustomerCompany(CustomerCompanyId id, String name, List<Organization> organizations) {

    public CustomerCompany {
        organizations = List.copyOf(organizations);
    }
}
