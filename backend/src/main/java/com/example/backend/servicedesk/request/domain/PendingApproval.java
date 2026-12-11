package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.delegation.domain.ApprovalDelegation;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public record PendingApproval(
        List<Participant> approvers,
        List<Participant> approvedBy,
        Set<UserId> voters,
        List<ApprovalDelegation> delegations,
        int needed,
        WorkflowStatus approved,
        WorkflowStatus declined) {

    public PendingApproval {
        approvers = List.copyOf(approvers);
        approvedBy = List.copyOf(approvedBy);
        voters = Set.copyOf(voters);
        delegations = List.copyOf(delegations);
    }

    public boolean involves(User user) {
        return approvers.stream().anyMatch(approver -> approver.id().equals(user.id()))
                || delegations.stream()
                        .anyMatch(delegation -> delegation.delegate().id().equals(user.id()));
    }

    public boolean awaits(User user) {
        return slotFor(user).isPresent();
    }

    public Optional<UserId> slotFor(User user) {
        if (voters.contains(user.id())) {
            return Optional.empty();
        }
        if (isApprover(user.id())) {
            return Optional.of(user.id()).filter(this::waitsOn);
        }
        return delegations.stream()
                .filter(delegation -> delegation.delegate().id().equals(user.id()))
                .map(ApprovalDelegation::delegator)
                .filter(this::waitsOn)
                .findFirst();
    }

    public Optional<WorkflowStatus> outcome(ApprovalDecision decision) {
        return switch (decision) {
            case APPROVED -> approvedBy.size() + 1 >= needed ? Optional.of(approved) : Optional.empty();
            case DECLINED -> Optional.of(declined);
        };
    }

    public Optional<Participant> approver(UserId slot) {
        return approvers.stream().filter(approver -> approver.id().equals(slot)).findFirst();
    }

    private boolean isApprover(UserId user) {
        return approvers.stream().anyMatch(candidate -> candidate.id().equals(user));
    }

    private boolean waitsOn(UserId approver) {
        return isApprover(approver)
                && approvedBy.stream().noneMatch(candidate -> candidate.id().equals(approver));
    }
}
