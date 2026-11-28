package com.example.backend.request.web;

import com.example.backend.request.domain.RequestStatus;
import jakarta.validation.constraints.NotNull;

record TransitionRequest(@NotNull RequestStatus status) {}
