package com.example.backend.request.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.ServiceProject;
import com.example.backend.request.domain.ChangePlan;
import com.example.backend.request.domain.Label;
import com.example.backend.request.domain.LabelPrefix;
import com.example.backend.request.domain.Labels;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.QueueFilter;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.team.domain.TeamId;
import com.example.backend.tenant.domain.ServiceAccountId;
import com.example.backend.workflow.domain.StatusId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public interface ServiceRequests {

    record Counts(long total, long recent) {}

    ServiceRequest open(
            ServiceProject project,
            RequestType type,
            RequestContent content,
            UserId reporter,
            @Nullable OrganizationId sharedWith,
            ServiceAccountId serviceAccount);

    Optional<ServiceRequest> findByKey(RequestKey key);

    Counts count(Duration recent);

    List<ServiceRequest> findByKeys(List<RequestKey> keys);

    List<ServiceRequest> findVisibleToCustomer(UserId customer);

    List<ServiceRequest> findAwaitingApproval(UserId approver);

    List<ServiceRequest> findQueue(QueueFilter filter, UserId viewer);

    boolean changeStatus(RequestId id, StatusId from, StatusId to);

    void assign(RequestId id, @Nullable UserId assignee);

    void assignTeam(RequestId id, @Nullable TeamId team);

    void share(RequestId id, @Nullable OrganizationId organization);

    Map<UserId, Integer> openCountsByAssignee(Set<UserId> people);

    void changePriority(RequestId id, Priority priority);

    void replaceLabels(RequestId id, Labels labels);

    List<Label> labelsStartingWith(LabelPrefix prefix, Set<ProjectKey> hidden, int limit);

    void touch(RequestId id);

    void linkProblem(RequestId incident, @Nullable RequestId problem);

    List<ServiceRequest> findIncidentsOf(RequestId problem);

    void planChange(RequestId change, ChangePlan plan);

    List<ServiceRequest> findChangesPlannedBetween(Instant from, Instant to);

    List<ServiceRequest> findActiveInProjectBetween(ProjectKey project, Instant from, Instant to);
}
