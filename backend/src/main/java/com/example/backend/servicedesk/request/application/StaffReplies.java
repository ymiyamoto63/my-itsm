package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ReplyApprovalRequested;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.ConflictException;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class StaffReplies {

    private final RequestChanges changes;
    private final RequestActivities activities;
    private final ItServiceAdministration itServices;
    private final ItServiceHandlers handlers;
    private final Users users;
    private final ApplicationEventPublisher events;

    StaffReplies(
            RequestChanges changes,
            RequestActivities activities,
            ItServiceAdministration itServices,
            ItServiceHandlers handlers,
            Users users,
            ApplicationEventPublisher events) {
        this.changes = changes;
        this.activities = activities;
        this.itServices = itServices;
        this.handlers = handlers;
        this.users = users;
        this.events = events;
    }

    @CanIgnoreReturnValue
    public Activity send(ServiceRequest request, User author, ActivityChange.Commented comment) {
        ItServiceKey itService = request.key().itService();
        if (comment.internal() || !needApproval(itService)) {
            return changes.comment(request.key(), Actor.of(author), comment);
        }
        List<Participant> approvers = approversOtherThan(author, itService);
        if (approvers.isEmpty()) {
            throw new ConflictException("no one but the author can approve replies in " + itService.value());
        }
        Activity held = activities.record(request.id(), Actor.of(author), comment.heldForApproval());
        events.publishEvent(new ReplyApprovalRequested(request, held, approvers));
        return held;
    }

    public boolean lackApprover(ServiceRequest request, User author) {
        ItServiceKey itService = request.key().itService();
        return needApproval(itService) && approversOtherThan(author, itService).isEmpty();
    }

    private boolean needApproval(ItServiceKey itService) {
        return itServices.getItService(itService).details().repliesNeedApproval();
    }

    private List<Participant> approversOtherThan(User author, ItServiceKey itService) {
        return handlers.approversOf(itService).stream()
                .filter(approver -> !approver.equals(author.id()))
                .map(users::findById)
                .flatMap(Optional::stream)
                .map(Participant::of)
                .toList();
    }
}
