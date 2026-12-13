package com.example.backend.servicedesk.replyapproval.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.servicedesk.replyapproval.domain.HeldReply;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.ActivityRecorded;
import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import com.example.backend.servicedesk.request.domain.ReplyDeclined;
import com.example.backend.servicedesk.request.domain.ReplyReview;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ReplyApprovals {

    private final ServiceRequests requests;
    private final RequestChanges changes;
    private final RequestActivities activities;
    private final ItServiceHandlers handlers;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ReplyApprovals(
            ServiceRequests requests,
            RequestChanges changes,
            RequestActivities activities,
            ItServiceHandlers handlers,
            ApplicationEventPublisher events,
            Clock clock) {
        this.requests = requests;
        this.changes = changes;
        this.activities = activities;
        this.handlers = handlers;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<HeldReply> awaiting(User approver) {
        List<ServiceRequest> found =
                requests.findWithRepliesAwaitingApproval(handlers.approvedBy(approver.id()), approver.id());
        Map<RequestId, List<Activity>> histories =
                activities.findByRequests(found.stream().map(ServiceRequest::id).toList());
        return found.stream()
                .flatMap(request -> histories.getOrDefault(request.id(), List.of()).stream()
                        .filter(activity -> awaits(activity, approver))
                        .map(activity -> new HeldReply(request, activity)))
                .toList();
    }

    @Transactional
    public void decide(
            User approver,
            RequestKey key,
            ActivityId id,
            @Nullable Instant seenEditedAt,
            ApprovalDecision decision,
            @Nullable String reason) {
        ServiceRequest request = changes.get(key);
        Activity reply = activities
                .find(request.id(), id)
                .filter(activity ->
                        activity.change() instanceof ActivityChange.Commented comment && comment.awaitsApproval())
                .orElseThrow(() -> new NotFoundException("no reply awaiting approval " + id.value()));
        if (!handlers.approvesFor(approver.id(), key.itService())) {
            throw new ForbiddenException(approver.displayName() + " cannot approve replies in " + key.value());
        }
        if (!awaits(reply, approver)) {
            throw new ForbiddenException("the author cannot approve their own reply");
        }
        ReplyReview decided = switch (decision) {
            case APPROVED -> ReplyReview.approvedBy(Participant.of(approver));
            case DECLINED -> {
                if (reason == null) {
                    throw new InvalidInputException("a declined reply needs a reason");
                }
                yield ReplyReview.declinedBy(Participant.of(approver), reason);
            }
        };
        if (!activities.decideReply(id, seenEditedAt, decided, clock.instant())) {
            throw new ConflictException("the reply was decided or changed since it was read");
        }
        Activity decidedReply = activities.find(request.id(), id).orElseThrow();
        if (decision == ApprovalDecision.APPROVED) {
            requests.touch(request.id());
            events.publishEvent(new ActivityRecorded(request, decidedReply));
        } else {
            events.publishEvent(new ReplyDeclined(request, decidedReply));
        }
    }

    private static boolean awaits(Activity activity, User approver) {
        return activity.change() instanceof ActivityChange.Commented comment
                && comment.awaitsApproval()
                && !activity.actor().is(Participant.of(approver));
    }
}
