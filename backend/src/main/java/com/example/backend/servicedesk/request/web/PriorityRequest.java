package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.Priority;
import jakarta.validation.constraints.NotNull;

record PriorityRequest(@NotNull Priority priority) {}
