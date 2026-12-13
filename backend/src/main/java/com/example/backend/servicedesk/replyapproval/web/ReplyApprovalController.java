package com.example.backend.servicedesk.replyapproval.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.replyapproval.application.ReplyApprovals;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReplyApprovalController {

    private final ReplyApprovals approvals;

    ReplyApprovalController(ReplyApprovals approvals) {
        this.approvals = approvals;
    }

    @GetMapping("/api/reply-approvals")
    List<HeldReplyResponse> awaiting(@AuthenticationPrincipal SignedInUser signedIn) {
        return approvals.awaiting(signedIn.user()).stream()
                .map(HeldReplyResponse::of)
                .toList();
    }

    @PostMapping("/api/requests/{key}/comments/{id}/approval")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decide(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody ReplyDecisionRequest body) {
        approvals.decide(
                signedIn.user(),
                RequestKey.parse(key),
                new ActivityId(id),
                body.editedAt(),
                body.decision(),
                body.reason());
    }
}
