package com.example.backend.task.application;

import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.task.domain.RequestTask;
import com.example.backend.task.domain.TaskDraft;
import com.example.backend.task.domain.TaskId;
import com.example.backend.task.domain.TaskStatus;
import com.example.backend.team.application.TeamDirectory;
import com.example.backend.team.domain.TeamId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class TaskBoard {

    public static final int MAX_PER_REQUEST = 50;

    private final RequestChanges requests;
    private final TeamDirectory teams;
    private final RequestTasks tasks;

    public TaskBoard(RequestChanges requests, TeamDirectory teams, RequestTasks tasks) {
        this.requests = requests;
        this.teams = teams;
        this.tasks = tasks;
    }

    @Transactional(readOnly = true)
    public List<RequestTask> tasksOf(RequestKey key) {
        return tasks.findFor(requests.get(key).id());
    }

    @Transactional
    public RequestTask add(User creator, RequestKey key, TaskDraft draft) {
        ServiceRequest request = requests.get(key);
        if (tasks.countFor(request.id()) >= MAX_PER_REQUEST) {
            throw new InvalidInputException("a request has at most " + MAX_PER_REQUEST + " tasks");
        }
        TaskId id = tasks.insert(request.id(), creator.id(), checked(request, draft));
        return tasks.find(request.id(), id).orElseThrow();
    }

    @Transactional
    public RequestTask change(RequestKey key, TaskId id, TaskDraft draft, TaskStatus status) {
        ServiceRequest request = requests.get(key);
        existing(request, id);
        tasks.update(id, checked(request, draft), status);
        return tasks.find(request.id(), id).orElseThrow();
    }

    @Transactional
    public void remove(RequestKey key, TaskId id) {
        ServiceRequest request = requests.get(key);
        existing(request, id);
        tasks.delete(id);
    }

    private TaskDraft checked(ServiceRequest request, TaskDraft draft) {
        TeamId team = draft.team() == null
                ? null
                : teams.inProject(request.key().project(), draft.team()).id();
        UserId assignee = draft.assignee() == null
                ? null
                : requests.assignable(request, draft.assignee()).id();
        return new TaskDraft(draft.title(), team, assignee);
    }

    private void existing(ServiceRequest request, TaskId id) {
        if (tasks.find(request.id(), id).isEmpty()) {
            throw new NotFoundException(
                    "no task " + id.value() + " on " + request.key().value());
        }
    }
}
