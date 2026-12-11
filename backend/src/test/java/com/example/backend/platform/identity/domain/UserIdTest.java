package com.example.backend.platform.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserIdTest {

    @Test
    void theMigrationAccountHasAnIdTheScreensAccept() {
        UUID id = UserId.MIGRATION_ACCOUNT.value();

        assertThat(id.version()).isBetween(1, 8);
        assertThat(id.variant()).isEqualTo(2);
        assertThat(UserId.MIGRATION_ACCOUNT.isMigrationAccount()).isTrue();
        assertThat(new UserId(UUID.randomUUID()).isMigrationAccount()).isFalse();
    }
}
