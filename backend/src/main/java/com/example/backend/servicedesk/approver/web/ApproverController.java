package com.example.backend.servicedesk.approver.web;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.approver.application.ApproverRoster;
import com.example.backend.servicedesk.request.domain.PendingApproval;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ApproverController {

    record ApproverBody(@NotNull String email) {}

    record ApproverResponse(UUID id, String displayName) {

        static ApproverResponse of(Participant participant) {
            return new ApproverResponse(participant.id().value(), participant.displayName());
        }
    }

    record ApprovalResponse(List<ApproverResponse> approvers, List<ApproverResponse> approvedBy, int needed) {

        static ApprovalResponse of(PendingApproval approval) {
            return new ApprovalResponse(
                    approval.approvers().stream().map(ApproverResponse::of).toList(),
                    approval.approvedBy().stream().map(ApproverResponse::of).toList(),
                    approval.needed());
        }
    }

    private final ApproverRoster roster;

    ApproverController(ApproverRoster roster) {
        this.roster = roster;
    }

    @PostMapping("/api/requests/{key}/approval/approvers")
    ApprovalResponse add(@PathVariable String key, @Valid @RequestBody ApproverBody body) {
        EmailAddress email = EmailAddress.parse(body.email())
                .orElseThrow(() -> new InvalidInputException("not an email address: " + body.email()));
        return ApprovalResponse.of(roster.add(RequestKey.parse(key), email));
    }

    @DeleteMapping("/api/requests/{key}/approval/approvers/{userId}")
    ApprovalResponse remove(@PathVariable String key, @PathVariable UUID userId) {
        return ApprovalResponse.of(roster.remove(RequestKey.parse(key), new UserId(userId)));
    }
}
