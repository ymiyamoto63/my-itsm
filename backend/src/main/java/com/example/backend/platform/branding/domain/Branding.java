package com.example.backend.platform.branding.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Branding(
        DeskName name, BrandColor color, @Nullable Instant logoUpdatedAt) {}
