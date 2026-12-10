package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.organization.domain.CustomerScopeId;
import java.util.List;
import java.util.function.Predicate;

public record Reader(boolean staff, boolean usesService, Predicate<CustomerScopeId> reaches) {

    public boolean isShown(Audience audience, List<CustomerScopeId> customers) {
        return staff
                || audience.showsToCustomer(
                        usesService, () -> customers.stream().anyMatch(reaches));
    }
}
