package com.example.backend.configuration.asset.domain;

public enum ImportProblem {
    UNKNOWN_TYPE,
    NAME_MISSING,
    NAME_TOO_LONG,
    TWO_CUSTOMERS,
    UNKNOWN_CUSTOMER,
    UNKNOWN_ATTRIBUTE,
    VALUE_TOO_LONG,
    UNKNOWN_OWNER,
    OWNER_OUTSIDE_CUSTOMER,
    DUPLICATE_IN_FILE,
    NAME_TAKEN
}
