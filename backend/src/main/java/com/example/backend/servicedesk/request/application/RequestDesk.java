package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.ChangePlan;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.LabelPrefix;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.QueueFilter;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ScheduledChange;
import com.example.backend.servicedesk.request.domain.Seen;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaCondition;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestDesk {

    public static final int QUEUE_LIMIT = ServiceLevels.MAX_REQUESTS;
    public static final int LABEL_SUGGESTIONS = 10;
    private static final Duration LONGEST_SCHEDULE = Duration.ofDays(92);

    private final ServiceRequests requests;
    private final RequestChanges changes;
    private final SlaClocks meter;
    private final PendingAttachments attachments;
    private final AgentScope scope;
    private final StaffReplies replies;

    public RequestDesk(
            ServiceRequests requests,
            RequestChanges changes,
            SlaClocks meter,
            PendingAttachments attachments,
            AgentScope scope,
            StaffReplies replies) {
        this.replies = replies;
        this.requests = requests;
        this.changes = changes;
        this.meter = meter;
        this.attachments = attachments;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> queue(User viewer, QueueFilter filter) {
        Set<ItServiceKey> closed = scope.closedTo(viewer);
        if (filter.sla() == SlaCondition.ANY) {
            return requests.findQueue(filter, viewer.id(), closed, QUEUE_LIMIT);
        }
        List<ServiceRequest> found = requests.findQueue(filter, viewer.id(), closed, null);
        Map<RequestKey, List<SlaClock>> clocks = meter.measure(found);
        return found.stream()
                .filter(request -> filter.sla().matches(clocks.getOrDefault(request.key(), List.of())))
                .limit(QUEUE_LIMIT)
                .toList();
    }

    @Transactional
    public ServiceRequest changeStatus(User actor, RequestKey key, StatusId to) {
        changes.moveTo(key, Actor.of(actor), to);
        return changes.get(key);
    }

    @Transactional
    public ServiceRequest assign(User actor, RequestKey key, @Nullable UserId assigneeId, @Nullable Seen<UserId> seen) {
        unchangedSince(key, seen, request -> {
            Participant assignee = request.assignee();
            return assignee == null ? null : assignee.id();
        });
        changes.assign(key, Actor.of(actor), assigneeId);
        return changes.get(key);
    }

    @Transactional
    public ServiceRequest assignTeam(User actor, RequestKey key, @Nullable TeamId team, @Nullable Seen<TeamId> seen) {
        unchangedSince(key, seen, request -> {
            TeamRef current = request.team();
            return current == null ? null : current.id();
        });
        changes.assignTeam(key, Actor.of(actor), team);
        return changes.get(key);
    }

    @Transactional
    public ServiceRequest changePriority(User actor, RequestKey key, Priority priority, @Nullable Seen<Priority> seen) {
        unchangedSince(key, seen, ServiceRequest::priority);
        changes.changePriority(key, Actor.of(actor), priority);
        return changes.get(key);
    }

    @Transactional
    public ServiceRequest changeLabels(User actor, RequestKey key, Labels labels, @Nullable Seen<Labels> seen) {
        unchangedSince(key, seen, ServiceRequest::labels);
        changes.changeLabels(key, Actor.of(actor), labels);
        return changes.get(key);
    }

    @Transactional(readOnly = true)
    public List<Label> labelsStartingWith(User viewer, String prefix) {
        return requests.labelsStartingWith(new LabelPrefix(prefix), scope.closedTo(viewer), LABEL_SUGGESTIONS);
    }

    @Transactional
    public ServiceRequest planChange(User actor, RequestKey key, ChangePlan plan) {
        changes.planChange(key, Actor.of(actor), plan);
        return changes.get(key);
    }

    @Transactional(readOnly = true)
    public List<ScheduledChange> changeSchedule(User viewer, Instant from, Instant to) {
        if (!to.isAfter(from) || Duration.between(from, to).compareTo(LONGEST_SCHEDULE) > 0) {
            throw new InvalidInputException("a schedule spans up to 92 days");
        }
        Set<ItServiceKey> closed = scope.closedTo(viewer);
        return ScheduledChange.of(requests.findChangesPlannedBetween(from, to).stream()
                .filter(request -> !closed.contains(request.key().itService()))
                .toList());
    }

    @Transactional
    public Activity comment(
            User actor,
            RequestKey key,
            String body,
            boolean internal,
            List<AttachmentId> attachmentIds,
            List<UserId> mentionIds) {
        ServiceRequest request = changes.get(key);
        return replies.send(
                request,
                actor,
                new ActivityChange.Commented(
                        body,
                        internal,
                        attachments.claim(actor, attachmentIds),
                        changes.mentionable(request, mentionIds)));
    }

    private <T> void unchangedSince(
            RequestKey key, @Nullable Seen<T> seen, Function<ServiceRequest, @Nullable T> field) {
        if (seen == null) {
            return;
        }
        requests.lock(Set.of(changes.get(key).id()));
        if (!seen.isStill(field.apply(changes.get(key)))) {
            throw new ConflictException(key.value() + " was changed by someone else; reload it before changing it");
        }
    }
}
