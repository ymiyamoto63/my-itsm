package com.example.backend.servicedesk.task.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.task.domain.RequestTask;
import com.example.backend.servicedesk.task.domain.TaskAssigned;
import com.example.backend.servicedesk.task.domain.TaskDraft;
import com.example.backend.servicedesk.task.domain.TaskEntry;
import com.example.backend.servicedesk.task.domain.TaskId;
import com.example.backend.servicedesk.task.domain.TaskStatus;
import com.example.backend.servicedesk.task.domain.TaskView;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class TaskBoard {

    public static final int MAX_PER_REQUEST = 50;
    public static final int MAX_LISTED = 200;

    private final RequestChanges requests;
    private final TeamDirectory teams;
    private final RequestTasks tasks;
    private final AgentScope scope;
    private final ApplicationEventPublisher events;

    public TaskBoard(
            RequestChanges requests,
            TeamDirectory teams,
            RequestTasks tasks,
            AgentScope scope,
            ApplicationEventPublisher events) {
        this.requests = requests;
        this.teams = teams;
        this.tasks = tasks;
        this.scope = scope;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<RequestTask> tasksOf(RequestKey key) {
        return tasks.findFor(requests.get(key).id());
    }

    @Transactional(readOnly = true)
    public List<TaskEntry> listFor(User viewer, TaskView view) {
        return tasks.findFor(viewer.id(), view, scope.closedTo(viewer), MAX_LISTED);
    }

    @Transactional
    public RequestTask add(User creator, RequestKey key, TaskDraft draft) {
        ServiceRequest request = requests.editable(key);
        if (tasks.countFor(request.id()) >= MAX_PER_REQUEST) {
            throw new InvalidInputException("a request has at most " + MAX_PER_REQUEST + " tasks");
        }
        TaskId id = tasks.insert(request.id(), creator.id(), checked(request, draft, null));
        RequestTask added = tasks.find(request.id(), id).orElseThrow();
        announce(creator, request, null, added);
        return added;
    }

    @Transactional
    public RequestTask change(User actor, RequestKey key, TaskId id, TaskDraft draft, TaskStatus status) {
        ServiceRequest request = requests.editable(key);
        RequestTask before = existing(request, id);
        tasks.update(id, checked(request, draft, before.assignee()), status);
        RequestTask after = tasks.find(request.id(), id).orElseThrow();
        announce(actor, request, before.assignee(), after);
        return after;
    }

    @Transactional
    public void remove(RequestKey key, TaskId id) {
        ServiceRequest request = requests.editable(key);
        tasks.delete(existing(request, id).id());
    }

    private void announce(User actor, ServiceRequest request, @Nullable Participant before, RequestTask task) {
        Participant assignee = task.assignee();
        if (assignee != null && !assignee.id().equals(actor.id()) && !Objects.equals(before, assignee)) {
            events.publishEvent(new TaskAssigned(request, task.title(), assignee));
        }
    }

    private TaskDraft checked(ServiceRequest request, TaskDraft draft, @Nullable Participant current) {
        TeamId team = draft.team() == null
                ? null
                : teams.inItService(request.key().itService(), draft.team()).id();
        UserId assignee = draft.assignee();
        if (assignee != null && (current == null || !current.id().equals(assignee))) {
            var _ = requests.assignable(request, assignee);
        }
        return new TaskDraft(draft.title(), team, assignee);
    }

    private RequestTask existing(ServiceRequest request, TaskId id) {
        return tasks.find(request.id(), id)
                .orElseThrow(() -> new NotFoundException(
                        "no task " + id.value() + " on " + request.key().value()));
    }
}
