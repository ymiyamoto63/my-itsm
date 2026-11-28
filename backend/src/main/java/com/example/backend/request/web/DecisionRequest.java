package com.example.backend.request.web;

import com.example.backend.request.domain.ApprovalDecision;
import jakarta.validation.constraints.NotNull;

record DecisionRequest(@NotNull ApprovalDecision decision) {}
