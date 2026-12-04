package com.example.backend.servicedesk.satisfaction.web;

import jakarta.validation.constraints.NotNull;

record RateRequest(@NotNull Integer rating, @NotNull String comment) {}
