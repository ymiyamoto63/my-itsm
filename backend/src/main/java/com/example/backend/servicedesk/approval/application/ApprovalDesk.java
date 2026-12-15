package com.example.backend.servicedesk.approval.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.application.Approvals;
import com.example.backend.servicedesk.request.application.RequestHistory;
import com.example.backend.servicedesk.request.application.RequestLocks;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.application.StatusChanges;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import com.example.backend.servicedesk.request.domain.PendingApproval;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
class ApprovalDesk implements Approvals {

    private final ServiceRequests requests;
    private final RequestPortal portal;
    private final RequestHistory history;
    private final StatusChanges statusChanges;
    private final RequestApprovals approvals;
    private final RequestLocks locks;
    private final ItServiceReach reach;
    private final Clock clock;

    ApprovalDesk(
            ServiceRequests requests,
            RequestPortal portal,
            RequestHistory history,
            StatusChanges statusChanges,
            RequestApprovals approvals,
            RequestLocks locks,
            ItServiceReach reach,
            Clock clock) {
        this.clock = clock;
        this.requests = requests;
        this.portal = portal;
        this.history = history;
        this.statusChanges = statusChanges;
        this.approvals = approvals;
        this.locks = locks;
        this.reach = reach;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequest> awaiting(User approver) {
        return requests.findAwaitingApproval(approver.id());
    }

    @Override
    @Transactional
    public ServiceRequest decide(User approver, RequestKey key, ApprovalDecision decision) {
        ServiceRequest request = locks.lock(portal.get(approver, key).key());
        PendingApproval approval = request.approval();
        if (approval == null) {
            throw new ConflictException(key.value() + " is not waiting for approval");
        }
        UserId slot = approval.slotFor(approver)
                .orElseThrow(() -> new ForbiddenException("only its approvers can decide on " + key.value()));
        if (!reach.mayApprove(approver, key.itService())) {
            throw new ForbiddenException(approver.displayName() + " can no longer approve in " + key.value());
        }
        Actor actor = Actor.of(approver);
        history.record(
                request,
                actor,
                new ActivityChange.ApprovalDecided(
                        decision,
                        slot.equals(approver.id())
                                ? null
                                : approval.approver(slot).orElse(null)));
        Optional<WorkflowStatus> outcome = approval.outcome(decision);
        if (outcome.isPresent()) {
            statusChanges.move(request, actor, outcome.get());
        } else {
            approvals.approve(request.id(), slot, approver.id(), clock.instant());
        }
        return requests.findByKey(key).orElseThrow();
    }
}
