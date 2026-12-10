package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;

public record Readership(Audience audience, List<CustomerScopeId> customers) {

    public static final int MAX_CUSTOMERS = 50;

    public Readership {
        customers = customers.stream().distinct().toList();
        if (customers.size() > MAX_CUSTOMERS) {
            throw new InvalidInputException("at most " + MAX_CUSTOMERS + " customers can be named");
        }
        if ((audience == Audience.CUSTOMERS) == customers.isEmpty()) {
            throw new InvalidInputException("customers are named exactly when only they are shown");
        }
    }
}
