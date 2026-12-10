package com.example.backend.servicedesk.servicefile.web;

import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record FileCustomer(
        @NotNull CustomerScope.Kind kind, @NotNull UUID id) {

    static FileCustomer of(CustomerScopeId customer) {
        return new FileCustomer(customer.kind(), customer.id());
    }

    CustomerScopeId ref() {
        return new CustomerScopeId(kind, id);
    }
}
