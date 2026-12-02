package com.example.backend.tenant.domain;

import java.util.UUID;

public record TenantId(UUID value) {

    public static final TenantId DEFAULT = new TenantId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
}
