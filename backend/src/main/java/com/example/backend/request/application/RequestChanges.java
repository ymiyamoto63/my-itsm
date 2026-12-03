package com.example.backend.request.application;

import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.application.ProjectAgentLists;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.ChangePlan;
import com.example.backend.request.domain.Labels;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.team.application.TeamDirectory;
import com.example.backend.team.domain.TeamId;
import com.example.backend.team.domain.TeamRef;
import com.example.backend.workflow.domain.StatusId;
import com.example.backend.workflow.domain.WorkflowStatus;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class RequestChanges {

    public interface UnfinishedWork {

        boolean remainsFor(RequestId request);
    }

    private final ServiceRequests requests;
    private final RequestHistory history;
    private final StatusChanges statusChanges;
    private final Users users;
    private final TeamDirectory teams;
    private final ProjectAgentLists projectAgents;
    private final ServiceAccountSelection serviceAccounts;
    private final List<UnfinishedWork> unfinished;

    RequestChanges(
            ServiceRequests requests,
            RequestHistory history,
            StatusChanges statusChanges,
            Users users,
            TeamDirectory teams,
            ProjectAgentLists projectAgents,
            ServiceAccountSelection serviceAccounts,
            List<UnfinishedWork> unfinished) {
        this.requests = requests;
        this.history = history;
        this.statusChanges = statusChanges;
        this.users = users;
        this.teams = teams;
        this.projectAgents = projectAgents;
        this.serviceAccounts = serviceAccounts;
        this.unfinished = List.copyOf(unfinished);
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
        if (heldOpen(request, next)) {
            throw new ConflictException(key.value() + " has unfinished tasks");
        }
        statusChanges.move(request, actor, next);
    }

    public boolean heldOpen(ServiceRequest request, WorkflowStatus next) {
        return !next.category().isOpen() && unfinished.stream().anyMatch(work -> work.remainsFor(request.id()));
    }

    public void assign(RequestKey key, Actor actor, @Nullable UserId assigneeId) {
        ServiceRequest request = get(key);
        Participant assignee = assigneeId == null ? null : assignable(request, assigneeId);
        if (Objects.equals(request.assignee(), assignee)) {
            return;
        }
        requests.assign(request.id(), assigneeId);
        history.record(request, actor, new ActivityChange.AssigneeChanged(request.assignee(), assignee));
    }

    public void assignTeam(RequestKey key, Actor actor, @Nullable TeamId teamId) {
        handOver(get(key), actor, teamId == null ? null : teams.inProject(key.project(), teamId));
    }

    public void handOver(RequestKey key, Actor actor, TeamRef team) {
        handOver(get(key), actor, team);
    }

    private void handOver(ServiceRequest request, Actor actor, @Nullable TeamRef team) {
        if (Objects.equals(request.team(), team)) {
            return;
        }
        requests.assignTeam(request.id(), team == null ? null : team.id());
        history.record(
                request,
                actor,
                new ActivityChange.TeamChanged(
                        request.team() == null ? null : request.team().name(), team == null ? null : team.name()));
        if (team != null && request.assignee() == null) {
            teams.nextAssignee(
                            team.id(),
                            requests::openCountsByAssignee,
                            candidate -> users.findById(candidate)
                                    .filter(user -> serviceAccounts.canSee(user, request.serviceAccount()))
                                    .isPresent())
                    .ifPresent(assignee -> {
                        requests.assign(request.id(), assignee.id());
                        history.record(request, actor, new ActivityChange.AssigneeChanged(null, assignee));
                    });
        }
    }

    public void changePriority(RequestKey key, Actor actor, Priority priority) {
        ServiceRequest request = get(key);
        if (request.priority() == priority) {
            return;
        }
        requests.changePriority(request.id(), priority);
        history.record(request, actor, new ActivityChange.PriorityChanged(request.priority(), priority));
    }

    public void changeLabels(RequestKey key, Actor actor, Labels labels) {
        ServiceRequest request = get(key);
        if (request.labels().equals(labels)) {
            return;
        }
        requests.replaceLabels(request.id(), labels);
        history.record(request, actor, new ActivityChange.LabelsChanged(request.labels(), labels));
    }

    @CanIgnoreReturnValue
    public Activity comment(RequestKey key, Actor actor, ActivityChange.Commented comment) {
        ServiceRequest request = get(key);
        Activity recorded = history.record(request, actor, comment);
        requests.touch(request.id());
        return recorded;
    }

    public void linkProblem(RequestKey key, Actor actor, @Nullable RequestKey problemKey) {
        ServiceRequest incident = get(key);
        if (incident.workCategory() != WorkCategory.INCIDENT) {
            throw new InvalidInputException("only an incident can be linked to a problem");
        }
        if (Objects.equals(incident.problem(), problemKey)) {
            return;
        }
        ServiceRequest problem = problemKey == null ? null : problemOf(incident, problemKey);
        requests.linkProblem(incident.id(), problem == null ? null : problem.id());
        history.record(incident, actor, new ActivityChange.ProblemLinked(incident.problem(), problemKey));
    }

    public void planChange(RequestKey key, Actor actor, ChangePlan plan) {
        ServiceRequest change = get(key);
        if (change.workCategory() != WorkCategory.CHANGE) {
            throw new InvalidInputException("only a change has a plan");
        }
        if (plan.equals(change.changePlan())) {
            return;
        }
        requests.planChange(change.id(), plan);
        history.record(change, actor, new ActivityChange.ChangePlanned(plan.risk()));
    }

    private ServiceRequest problemOf(ServiceRequest incident, RequestKey key) {
        return requests.findByKey(key)
                .filter(problem -> problem.workCategory() == WorkCategory.PROBLEM
                        && problem.key().project().equals(incident.key().project()))
                .orElseThrow(() -> new InvalidInputException(key.value() + " is not a problem of this project"));
    }

    public List<Participant> mentionable(ServiceRequest request, Collection<UserId> ids) {
        return ids.stream()
                .distinct()
                .map(id -> users.findById(id)
                        .filter(user -> user.role().isStaff())
                        .filter(user -> serviceAccounts.canSee(user, request.serviceAccount()))
                        .map(Participant::of)
                        .orElseThrow(() -> new InvalidInputException(
                                "only agents and admins who work on the request can be mentioned")))
                .toList();
    }

    public Participant assignable(ServiceRequest request, UserId id) {
        ProjectKey project = request.key().project();
        User user = users.findById(id)
                .filter(found -> found.role().isStaff())
                .orElseThrow(() -> new InvalidInputException("only agents and admins can be assigned"));
        if (user.role() == Role.AGENT && projectAgents.closedTo(id).contains(project)) {
            throw new InvalidInputException(user.displayName() + " does not handle " + project.value());
        }
        if (!serviceAccounts.canSee(user, request.serviceAccount())) {
            throw new InvalidInputException(user.displayName() + " does not work in the service account of "
                    + request.key().value());
        }
        return Participant.of(user);
    }
}
