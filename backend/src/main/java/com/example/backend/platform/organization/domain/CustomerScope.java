package com.example.backend.platform.organization.domain;

import java.util.UUID;

public record CustomerScope(Kind kind, UUID id, String name) {

    public enum Kind {
        ORGANIZATION,
        COMPANY
    }

    public CustomerScopeId ref() {
        return new CustomerScopeId(kind, id);
    }

    public static CustomerScope of(Organization organization) {
        return new CustomerScope(Kind.ORGANIZATION, organization.id().value(), organization.name());
    }

    public static CustomerScope of(CustomerCompany company) {
        return new CustomerScope(Kind.COMPANY, company.id().value(), company.name());
    }
}
