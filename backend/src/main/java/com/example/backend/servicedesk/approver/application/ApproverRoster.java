package com.example.backend.servicedesk.approver.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.servicedesk.request.application.RequestApprovals;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.ApprovalRequested;
import com.example.backend.servicedesk.request.domain.PendingApproval;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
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
    private final ItServiceReach reach;
    private final Organizations organizations;
    private final ApplicationEventPublisher events;

    public ApproverRoster(
            RequestChanges changes,
            RequestApprovals approvals,
            Users users,
            ItServiceReach reach,
            Organizations organizations,
            ApplicationEventPublisher events) {
        this.changes = changes;
        this.approvals = approvals;
        this.users = users;
        this.reach = reach;
        this.organizations = organizations;
        this.events = events;
    }

    @Transactional
    public PendingApproval add(RequestKey key, EmailAddress email) {
        approvals.lock(changes.editable(key).id());
        ServiceRequest request = changes.get(key);
        PendingApproval approval = pending(request);
        UserAccount account = users.findAccountByEmail(email)
                .filter(found -> !found.deactivated())
                .orElseThrow(() -> new InvalidInputException("no active user " + email.value()));
        User added = account.user();
        if (approval.involves(added)) {
            throw new InvalidInputException(email.value() + " already approves " + key.value());
        }
        if (!reach.mayApprove(added, key.itService())) {
            throw new InvalidInputException(
                    email.value() + " cannot approve in " + key.itService().value());
        }
        if (!added.role().isStaff()
                && !organizations
                        .membershipsOf(request.reporter().id())
                        .sharesACompanyWith(organizations.membershipsOf(added.id()))) {
            throw new InvalidInputException(email.value() + " is not in the company of the reporter of " + key.value());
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
        approvals.lock(changes.editable(key).id());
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
