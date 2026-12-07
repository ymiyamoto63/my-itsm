package com.example.backend.selfservice.knowledge.web;

import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record ArticleCustomer(
        @NotNull CustomerScope.Kind kind, @NotNull UUID id) {

    static ArticleCustomer of(CustomerScopeId customer) {
        return new ArticleCustomer(customer.kind(), customer.id());
    }

    CustomerScopeId ref() {
        return new CustomerScopeId(kind, id);
    }
}
