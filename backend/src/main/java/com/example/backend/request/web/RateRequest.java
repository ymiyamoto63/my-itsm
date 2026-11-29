package com.example.backend.request.web;

import jakarta.validation.constraints.NotNull;

record RateRequest(@NotNull Integer rating, @NotNull String comment) {}
