package com.example.backend.servicedesk.retention.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DataPurgedTest {

    private static final User ADMIN =
            new User(new UserId(UUID.randomUUID()), new EmailAddress("admin@example.com"), "管理者", Role.ADMIN);

    @Test
    void isEmptyOnlyWhenNothingWasRemoved() {
        assertThat(purged(List.of(), 0, 0, List.of()).isEmpty()).isTrue();
        assertThat(purged(List.of(RequestKey.parse("IT-1")), 0, 0, List.of()).isEmpty())
                .isFalse();
        assertThat(purged(List.of(), 1, 0, List.of()).isEmpty()).isFalse();
        assertThat(purged(List.of(), 0, 1, List.of()).isEmpty()).isFalse();
        assertThat(purged(List.of(), 0, 0, List.of("会社")).isEmpty()).isFalse();
    }

    private static DataPurged purged(
            List<RequestKey> requests, int attachments, int serviceFiles, List<String> companies) {
        return new DataPurged(ADMIN, requests, attachments, serviceFiles, companies, 0, 0);
    }
}
