package com.example.backend.serviceaccount.web;

import jakarta.validation.constraints.NotNull;

record MemberRequest(@NotNull String email) {}
