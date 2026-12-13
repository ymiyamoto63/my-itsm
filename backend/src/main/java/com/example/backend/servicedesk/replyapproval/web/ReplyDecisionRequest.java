package com.example.backend.servicedesk.replyapproval.web;

import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

record ReplyDecisionRequest(
        @NotNull ApprovalDecision decision,
        @Nullable String reason,
        @Nullable Instant editedAt) {}
