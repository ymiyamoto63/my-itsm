package com.example.backend.request.application;

import com.example.backend.identity.application.StaffDirectory;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.QueueFilter;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.SlaClock;
import com.example.backend.request.domain.SlaCondition;
import com.example.backend.request.domain.StatusId;
import com.example.backend.request.domain.WorkflowStatus;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestDesk {

    public static final int QUEUE_LIMIT = ServiceLevels.MAX_REQUESTS;

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final StatusChanges statusChanges;
    private final StaffDirectory staff;
    private final SlaMeter meter;

    public RequestDesk(
            ServiceRequests requests,
            RequestHistory history,
            StatusChanges statusChanges,
            StaffDirectory staff,
            SlaMeter meter) {
        this.requests = requests;
        this.history = history;
        this.statusChanges = statusChanges;
        this.staff = staff;
        this.meter = meter;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> queue(User viewer, QueueFilter filter) {
        List<ServiceRequest> found = requests.findQueue(filter, viewer.id());
        if (filter.sla() != SlaCondition.ANY) {
            Map<RequestKey, List<SlaClock>> clocks = meter.measure(found);
            found = found.stream()
                    .filter(request -> filter.sla().matches(clocks.getOrDefault(request.key(), List.of())))
                    .toList();
        }
        return found.stream().limit(QUEUE_LIMIT).toList();
    }

    private ServiceRequest get(RequestKey key) {
        return requests.findByKey(key).orElseThrow(() -> new NotFoundException("no request " + key.value()));
    }

    @Transactional
    public ServiceRequest changeStatus(User actor, RequestKey key, StatusId to) {
        ServiceRequest request = get(key);
        WorkflowStatus next = request.nextStatuses().stream()
                .filter(status -> status.id().equals(to))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException(
                        "a request cannot move from " + request.status().name() + " to that status"));
        statusChanges.move(request, Participant.of(actor), next);
        return get(key);
    }

    @Transactional
    public ServiceRequest assign(User actor, RequestKey key, @Nullable UserId assigneeId) {
        ServiceRequest request = get(key);
        Participant assignee = assigneeId == null ? null : staffMember(assigneeId);
        if (Objects.equals(request.assignee(), assignee)) {
            return request;
        }
        requests.assign(request.id(), assigneeId);
        history.record(
                request, Participant.of(actor), new ActivityChange.AssigneeChanged(request.assignee(), assignee));
        return get(key);
    }

    @Transactional
    public ServiceRequest changePriority(User actor, RequestKey key, Priority priority) {
        ServiceRequest request = get(key);
        if (request.priority() == priority) {
            return request;
        }
        requests.changePriority(request.id(), priority);
        history.record(
                request, Participant.of(actor), new ActivityChange.PriorityChanged(request.priority(), priority));
        return get(key);
    }

    @Transactional
    public Activity comment(User actor, RequestKey key, String body, boolean internal) {
        ServiceRequest request = get(key);
        Activity comment = history.record(request, Participant.of(actor), new ActivityChange.Commented(body, internal));
        requests.touch(request.id());
        return comment;
    }

    private Participant staffMember(UserId id) {
        return staff.findStaff(id)
                .map(Participant::of)
                .orElseThrow(() -> new InvalidInputException("only agents and admins can be assigned"));
    }
}
