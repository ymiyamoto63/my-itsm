package com.example.backend.serviceaccount.web;

import jakarta.validation.constraints.NotNull;

record PlaceRequest(@NotNull String name) {}
