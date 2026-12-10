package com.example.backend.platform.itservice.domain;

import java.util.function.BooleanSupplier;

public enum Audience {
    PUBLIC,
    CONTRACTED,
    CUSTOMERS,
    STAFF;

    public boolean showsToCustomer(boolean usesService, BooleanSupplier named) {
        return switch (this) {
            case PUBLIC -> true;
            case CONTRACTED -> usesService;
            case CUSTOMERS -> usesService && named.getAsBoolean();
            case STAFF -> false;
        };
    }

    public boolean reachesEveryCustomer() {
        return this == PUBLIC || this == CONTRACTED;
    }
}
