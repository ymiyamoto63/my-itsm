package com.example.backend.request.application;

import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.Participant;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.StatusId;
import com.example.backend.request.domain.WorkflowStatus;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class RequestChanges {

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final StatusChanges statusChanges;
    private final Users users;

    RequestChanges(ServiceRequests requests, RequestHistory history, StatusChanges statusChanges, Users users) {
        this.requests = requests;
        this.history = history;
        this.statusChanges = statusChanges;
        this.users = users;
    }

    public ServiceRequest get(RequestKey key) {
        return requests.findByKey(key).orElseThrow(() -> new NotFoundException("no request " + key.value()));
    }

    public void moveTo(RequestKey key, Actor actor, StatusId to) {
        ServiceRequest request = get(key);
        WorkflowStatus next = request.nextStatuses().stream()
                .filter(status -> status.id().equals(to))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException(
                        "a request cannot move from " + request.status().name() + " to that status"));
        statusChanges.move(request, actor, next);
    }

    public void assign(RequestKey key, Actor actor, @Nullable UserId assigneeId) {
        ServiceRequest request = get(key);
        Participant assignee = assigneeId == null ? null : staffMember(assigneeId);
        if (Objects.equals(request.assignee(), assignee)) {
            return;
        }
        requests.assign(request.id(), assigneeId);
        history.record(request, actor, new ActivityChange.AssigneeChanged(request.assignee(), assignee));
    }

    public void changePriority(RequestKey key, Actor actor, Priority priority) {
        ServiceRequest request = get(key);
        if (request.priority() == priority) {
            return;
        }
        requests.changePriority(request.id(), priority);
        history.record(request, actor, new ActivityChange.PriorityChanged(request.priority(), priority));
    }

    public Activity comment(RequestKey key, Actor actor, String body, boolean internal) {
        ServiceRequest request = get(key);
        Activity comment = history.record(request, actor, new ActivityChange.Commented(body, internal));
        requests.touch(request.id());
        return comment;
    }

    private Participant staffMember(UserId id) {
        return users.findById(id)
                .filter(user -> user.role().isStaff())
                .map(Participant::of)
                .orElseThrow(() -> new InvalidInputException("only agents and admins can be assigned"));
    }
}
