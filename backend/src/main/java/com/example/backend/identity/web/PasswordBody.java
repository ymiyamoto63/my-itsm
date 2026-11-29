package com.example.backend.identity.web;

import jakarta.validation.constraints.NotNull;

record PasswordBody(@NotNull String password) {}
