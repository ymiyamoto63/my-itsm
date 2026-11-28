package com.example.backend.organization.web;

import jakarta.validation.constraints.NotNull;

record MemberRequest(@NotNull String email) {}
