package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.domain.Role;
import jakarta.validation.constraints.NotNull;

record UserUpdateBody(@NotNull String displayName, @NotNull Role role, boolean active) {}
