package com.example.backend.platform.organization.web;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

record MoveRequest(@NotNull UUID companyId) {}
