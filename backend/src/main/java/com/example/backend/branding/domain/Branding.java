package com.example.backend.branding.domain;

import com.example.backend.tenant.domain.TenantName;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Branding(TenantName name, @Nullable Instant logoUpdatedAt) {}
