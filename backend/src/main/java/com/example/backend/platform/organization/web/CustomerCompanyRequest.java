package com.example.backend.platform.organization.web;

import jakarta.validation.constraints.NotNull;

record CustomerCompanyRequest(@NotNull String name) {}
