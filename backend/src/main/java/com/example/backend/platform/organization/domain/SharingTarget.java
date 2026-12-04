package com.example.backend.platform.organization.domain;

import java.util.UUID;

public record SharingTarget(Kind kind, UUID id, String name) {

    public enum Kind {
        ORGANIZATION,
        COMPANY
    }

    public static SharingTarget of(Organization organization) {
        return new SharingTarget(Kind.ORGANIZATION, organization.id().value(), organization.name());
    }

    public static SharingTarget of(CustomerCompany company) {
        return new SharingTarget(Kind.COMPANY, company.id().value(), company.name());
    }
}
