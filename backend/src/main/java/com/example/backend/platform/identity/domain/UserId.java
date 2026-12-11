package com.example.backend.platform.identity.domain;

import java.util.UUID;

public record UserId(UUID value) {

    public static final UserId MIGRATION_ACCOUNT = new UserId(UUID.fromString("00000000-0000-4000-8000-000000000001"));

    public boolean isMigrationAccount() {
        return equals(MIGRATION_ACCOUNT);
    }
}
