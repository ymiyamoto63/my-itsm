package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.application.Approvals;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ApprovalController {

    private final RequestResponses responses;
    private final Approvals approvals;

    ApprovalController(Approvals approvals, RequestResponses responses) {
        this.responses = responses;
        this.approvals = approvals;
    }

    @GetMapping("/api/approvals")
    List<RequestResponse> awaiting(@AuthenticationPrincipal SignedInUser signedIn) {
        return responses.list(approvals.awaiting(signedIn.user()), signedIn.user());
    }

    @PostMapping("/api/requests/{key}/approval")
    RequestResponse decide(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody DecisionRequest body) {
        return responses.of(approvals.decide(signedIn.user(), RequestKey.parse(key), body.decision()), signedIn.user());
    }
}
