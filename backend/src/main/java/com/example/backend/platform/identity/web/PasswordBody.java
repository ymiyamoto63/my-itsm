package com.example.backend.platform.identity.web;

import jakarta.validation.constraints.NotNull;

record PasswordBody(@NotNull String password) {}
