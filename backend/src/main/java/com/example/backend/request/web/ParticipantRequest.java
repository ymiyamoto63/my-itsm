package com.example.backend.request.web;

import jakarta.validation.constraints.NotNull;

record ParticipantRequest(@NotNull String email) {}
