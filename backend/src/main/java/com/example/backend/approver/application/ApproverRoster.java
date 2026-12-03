package com.example.backend.approver.application;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.application.AgentScope;
import com.example.backend.request.application.RequestApprovals;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.ApprovalRequested;
import com.example.backend.request.domain.PendingApproval;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ApproverRoster {

    public static final int MAX_APPROVERS = 10;

    private final RequestChanges changes;
    private final RequestApprovals approvals;
    private final Users users;
    private final AgentScope scope;
    private final ApplicationEventPublisher events;
    private final ServiceAccountSelection serviceAccounts;

    public ApproverRoster(
            RequestChanges changes,
            RequestApprovals approvals,
            Users users,
            AgentScope scope,
            ApplicationEventPublisher events,
            ServiceAccountSelection serviceAccounts) {
        this.changes = changes;
        this.approvals = approvals;
        this.users = users;
        this.scope = scope;
        this.events = events;
        this.serviceAccounts = serviceAccounts;
    }

    @Transactional
    public PendingApproval add(RequestKey key, EmailAddress email) {
        ServiceRequest request = changes.get(key);
        PendingApproval approval = pending(request);
        UserAccount account = users.findAccountByEmail(email)
                .filter(found -> !found.deactivated())
                .orElseThrow(() -> new InvalidInputException("no active user " + email.value()));
        User added = account.user();
        if (approval.involves(added)) {
            throw new InvalidInputException(email.value() + " already approves " + key.value());
        }
        if (!scope.handles(added, key.project())) {
            throw new InvalidInputException(
                    email.value() + " does not handle " + key.project().value());
        }
        if (!serviceAccounts.canSee(added, request.serviceAccount())) {
            throw new InvalidInputException(email.value() + " does not work in the service account of " + key.value());
        }
        if (approval.approvers().size() >= MAX_APPROVERS) {
            throw new InvalidInputException("an approval has at most " + MAX_APPROVERS + " approvers");
        }
        approvals.addApprover(request.id(), added.id());
        events.publishEvent(new ApprovalRequested(request, List.of(Participant.of(added))));
        return pending(changes.get(key));
    }

    @Transactional
    public PendingApproval remove(RequestKey key, UserId removed) {
        ServiceRequest request = changes.get(key);
        PendingApproval approval = pending(request);
        if (approval.approvers().stream().noneMatch(approver -> approver.id().equals(removed))) {
            throw new NotFoundException("no approver " + removed.value() + " in " + key.value());
        }
        if (approval.approvedBy().stream().anyMatch(approver -> approver.id().equals(removed))) {
            throw new InvalidInputException("an approver who has approved stays on " + key.value());
        }
        if (approval.approvers().size() - 1 < approval.needed()) {
            throw new InvalidInputException(key.value() + " needs " + approval.needed() + " approvers");
        }
        approvals.removeApprover(request.id(), removed);
        return pending(changes.get(key));
    }

    private static PendingApproval pending(ServiceRequest request) {
        PendingApproval approval = request.approval();
        if (approval == null) {
            throw new ConflictException(request.key().value() + " is not waiting for approval");
        }
        return approval;
    }
}
