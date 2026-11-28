package com.example.backend.project.web;

import jakarta.validation.constraints.NotNull;

record ProjectRequest(
        @NotNull String key, @NotNull String name, @NotNull String description) {}
