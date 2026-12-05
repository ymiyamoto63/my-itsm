package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.application.SupportDeskAgentLists;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ChangePlan;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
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
    private final SupportDeskAgentLists supportDeskAgents;
    private final List<UnfinishedWork> unfinished;

    RequestChanges(
            ServiceRequests requests,
            RequestHistory history,
            StatusChanges statusChanges,
            Users users,
            TeamDirectory teams,
            SupportDeskAgentLists supportDeskAgents,
            List<UnfinishedWork> unfinished) {
        this.requests = requests;
        this.history = history;
        this.statusChanges = statusChanges;
        this.users = users;
        this.teams = teams;
        this.supportDeskAgents = supportDeskAgents;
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
        handOver(get(key), actor, teamId == null ? null : teams.inSupportDesk(key.supportDesk(), teamId));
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
                                    .filter(user -> handles(user, request.key().supportDesk()))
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
                        && problem.key().supportDesk().equals(incident.key().supportDesk()))
                .orElseThrow(() -> new InvalidInputException(key.value() + " is not a problem of this supportDesk"));
    }

    public List<Participant> mentionable(ServiceRequest request, Collection<UserId> ids) {
        return ids.stream()
                .distinct()
                .map(id -> users.findById(id)
                        .filter(user -> user.role().isStaff())
                        .map(Participant::of)
                        .orElseThrow(() -> new InvalidInputException(
                                "only agents and admins who work on the request can be mentioned")))
                .toList();
    }

    private boolean handles(User user, SupportDeskKey supportDesk) {
        return user.role() != Role.AGENT
                || !supportDeskAgents.closedTo(user.id()).contains(supportDesk);
    }

    public Participant assignable(ServiceRequest request, UserId id) {
        SupportDeskKey supportDesk = request.key().supportDesk();
        User user = users.findById(id)
                .filter(found -> found.role().isStaff())
                .orElseThrow(() -> new InvalidInputException("only agents and admins can be assigned"));
        if (!handles(user, supportDesk)) {
            throw new InvalidInputException(user.displayName() + " does not handle " + supportDesk.value());
        }
        return Participant.of(user);
    }
}
