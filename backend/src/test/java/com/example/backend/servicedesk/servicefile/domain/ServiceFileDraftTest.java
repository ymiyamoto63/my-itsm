package com.example.backend.servicedesk.servicefile.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.Readership;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.CustomerScopeId;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ServiceFileDraftTest {

    private static final Instant NOW = Instant.parse("2026-12-10T00:00:00Z");

    @ParameterizedTest
    @Requirement(id = "R69-0-97")
    @CsvSource({
        "CUSTOMERS, true, false",
        "STAFF, true, false",
        "PUBLIC, true, true",
        "CONTRACTED, true, true",
        "CUSTOMERS, false, true",
        "STAFF, false, true"
    })
    void approvalIsNeededUnlessALeadNamesTheCustomersOrKeepsItForStaff(
            Audience audience, boolean lead, boolean needed) {
        assertThat(draft(audience, null).needsApproval(lead)).isEqualTo(needed);
    }

    @Test
    @Requirement(id = "R69-0-99")
    void aFileExpiresOnlyInTheFuture() {
        draft(Audience.STAFF, null).checkExpiresAfter(NOW);
        draft(Audience.STAFF, NOW.plusSeconds(1)).checkExpiresAfter(NOW);
        assertThatThrownBy(() -> draft(Audience.STAFF, NOW).checkExpiresAfter(NOW))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void theTitleIsRequired() {
        assertThatThrownBy(() ->
                        new ServiceFileDraft(" ", FileKind.OTHER, new Readership(Audience.STAFF, List.of()), null))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new ServiceFileDraft(" 手順書 ", FileKind.OTHER, new Readership(Audience.STAFF, List.of()), null)
                        .title())
                .isEqualTo("手順書");
    }

    private static ServiceFileDraft draft(Audience audience, @Nullable Instant expiresAt) {
        List<CustomerScopeId> customers = audience == Audience.CUSTOMERS
                ? List.of(new CustomerScopeId(CustomerScope.Kind.COMPANY, UUID.randomUUID()))
                : List.of();
        return new ServiceFileDraft("手順書", FileKind.OTHER, new Readership(audience, customers), expiresAt);
    }
}
