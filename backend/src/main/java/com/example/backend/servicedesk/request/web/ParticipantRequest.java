package com.example.backend.servicedesk.request.web;

import jakarta.validation.constraints.NotNull;

record ParticipantRequest(@NotNull String email) {}
