package com.example.backend.platform.itservice.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.Reader;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReadersTest {

    private final Readers readers =
            new Readers(mock(PortalAudiences.class), mock(Organizations.class), mock(CustomerCompanies.class));

    @Test
    void staffReadForEveryCustomer() {
        User agent = new User(new UserId(UUID.randomUUID()), new EmailAddress("agent@example.com"), "担当者", Role.AGENT);

        Reader reader = readers.of(agent, new ItServiceId(UUID.randomUUID()));

        assertThat(reader.staff()).isTrue();
        assertThat(reader.usesService()).isTrue();
        assertThat(reader.reaches().test(new CustomerScopeId(CustomerScope.Kind.ORGANIZATION, UUID.randomUUID())))
                .isTrue();
    }
}
