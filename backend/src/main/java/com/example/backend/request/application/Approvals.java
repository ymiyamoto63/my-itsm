package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.ApprovalDecision;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.PendingApproval;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class Approvals {

    private final ServiceRequests requests;
    private final RequestPortal portal;
    private final RequestHistory history;
    private final StatusChanges statusChanges;

    public Approvals(
            ServiceRequests requests, RequestPortal portal, RequestHistory history, StatusChanges statusChanges) {
        this.requests = requests;
        this.portal = portal;
        this.history = history;
        this.statusChanges = statusChanges;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> awaiting(User approver) {
        return requests.findAwaitingApproval(approver.id());
    }

    @Transactional
    public ServiceRequest decide(User approver, RequestKey key, ApprovalDecision decision) {
        ServiceRequest request = portal.get(approver, key);
        PendingApproval approval = request.approval();
        if (approval == null) {
            throw new ConflictException(key.value() + " is not waiting for approval");
        }
        if (!approval.awaits(approver)) {
            throw new ForbiddenException("only its approvers can decide on " + key.value());
        }
        Participant actor = Participant.of(approver);
        history.record(request, actor, new ActivityChange.ApprovalDecided(decision));
        statusChanges.move(request, actor, approval.outcome(decision));
        return requests.findByKey(key).orElseThrow();
    }
}
