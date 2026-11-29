package com.example.backend.identity.web;

import com.example.backend.identity.domain.Role;
import jakarta.validation.constraints.NotNull;

record UserUpdateBody(@NotNull String displayName, @NotNull Role role, boolean active) {}
