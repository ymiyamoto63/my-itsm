package com.example.backend.selfservice.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.Readership;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ArticleDraftTest {

    private static final CustomerScopeId COMPANY = new CustomerScopeId(CustomerScope.Kind.COMPANY, UUID.randomUUID());

    @Test
    @Requirement(id = "R69-0-364")
    void onlyArticlesForNamedCustomersNameCustomers() {
        assertThat(new ArticleDraft("t", "b", true, Audience.CUSTOMERS, List.of(COMPANY, COMPANY)).customers())
                .containsExactly(COMPANY);
        assertThatThrownBy(() -> new ArticleDraft("t", "b", true, Audience.CUSTOMERS, List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new ArticleDraft("t", "b", true, Audience.CONTRACTED, List.of(COMPANY)))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-364")
    void customersAreLimited() {
        List<CustomerScopeId> most = IntStream.range(0, Readership.MAX_CUSTOMERS)
                .mapToObj(i -> new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, UUID.randomUUID()))
                .toList();
        assertThat(new ArticleDraft("t", "b", true, Audience.CUSTOMERS, most).customers())
                .hasSize(Readership.MAX_CUSTOMERS);
        List<CustomerScopeId> tooMany = IntStream.rangeClosed(0, Readership.MAX_CUSTOMERS)
                .mapToObj(i -> new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, UUID.randomUUID()))
                .toList();
        assertThatThrownBy(() -> new ArticleDraft("t", "b", true, Audience.CUSTOMERS, tooMany))
                .isInstanceOf(InvalidInputException.class);
    }
}
