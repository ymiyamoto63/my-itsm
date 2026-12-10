package com.example.backend.platform.organization.domain;

public enum CustomerImportProblem {
    COMPANY_MISSING,
    COMPANY_TOO_LONG,
    ORGANIZATION_TOO_LONG,
    ORGANIZATION_IN_OTHER_COMPANY,
    ORGANIZATION_MISSING,
    INVALID_EMAIL,
    NOT_A_CUSTOMER,
    NAME_MISSING,
    NAME_TOO_LONG
}
