package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import jakarta.validation.constraints.NotNull;

record DecisionRequest(@NotNull ApprovalDecision decision) {}
