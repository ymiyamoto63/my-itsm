package com.example.backend.organization.web;

import jakarta.validation.constraints.NotNull;

record OrganizationRequest(@NotNull String name) {}
