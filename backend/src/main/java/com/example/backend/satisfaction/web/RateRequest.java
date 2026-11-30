package com.example.backend.satisfaction.web;

import jakarta.validation.constraints.NotNull;

record RateRequest(@NotNull Integer rating, @NotNull String comment) {}
