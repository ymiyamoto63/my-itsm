package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.domain.Role;
import jakarta.validation.constraints.NotNull;

record InvitationBody(
        @NotNull String email,
        @NotNull String displayName,
        @NotNull Role role) {}
