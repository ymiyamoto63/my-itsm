package com.example.backend.request.web;

import com.example.backend.request.domain.Priority;
import jakarta.validation.constraints.NotNull;

record PriorityRequest(@NotNull Priority priority) {}
