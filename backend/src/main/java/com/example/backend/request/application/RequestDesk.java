package com.example.backend.request.application;

import com.example.backend.identity.application.StaffDirectory;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.QueueView;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestDesk {

    private final ServiceRequests requests;
    private final RequestActivities activities;
    private final StaffDirectory staff;

    public RequestDesk(ServiceRequests requests, RequestActivities activities, StaffDirectory staff) {
        this.requests = requests;
        this.activities = activities;
        this.staff = staff;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> queue(User viewer, QueueView view) {
        return requests.findQueue(view, viewer.id());
    }

    private ServiceRequest get(RequestKey key) {
        return requests.findByKey(key).orElseThrow(() -> new NotFoundException("no request " + key.value()));
    }

    @Transactional
    public ServiceRequest changeStatus(User actor, RequestKey key, RequestStatus to) {
        ServiceRequest request = get(key);
        if (!request.status().next().contains(to)) {
            throw new InvalidInputException("a request cannot move from " + request.status() + " to " + to);
        }
        if (!requests.changeStatus(request.id(), request.status(), to)) {
            throw new ConflictException("request " + key.value() + " was changed by someone else");
        }
        activities.record(request.id(), participant(actor), new ActivityChange.StatusChanged(request.status(), to));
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
        activities.record(
                request.id(), participant(actor), new ActivityChange.AssigneeChanged(request.assignee(), assignee));
        return get(key);
    }

    @Transactional
    public ServiceRequest changePriority(User actor, RequestKey key, Priority priority) {
        ServiceRequest request = get(key);
        if (request.priority() == priority) {
            return request;
        }
        requests.changePriority(request.id(), priority);
        activities.record(
                request.id(), participant(actor), new ActivityChange.PriorityChanged(request.priority(), priority));
        return get(key);
    }

    @Transactional
    public Activity comment(User actor, RequestKey key, String body, boolean internal) {
        ServiceRequest request = get(key);
        Activity comment =
                activities.record(request.id(), participant(actor), new ActivityChange.Commented(body, internal));
        requests.touch(request.id());
        return comment;
    }

    private static Participant participant(User user) {
        return new Participant(user.id(), user.displayName());
    }

    private Participant staffMember(UserId id) {
        return staff.findStaff(id)
                .map(RequestDesk::participant)
                .orElseThrow(() -> new InvalidInputException("only agents and admins can be assigned"));
    }
}
