package com.example.backend.servicedesk.request.application;

import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.domain.CustomerRequestFilter;
import com.example.backend.servicedesk.request.domain.CustomerRequestPage;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.LabelPrefix;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.PastRequest;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.QueueFilter;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public interface ServiceRequests {

    ServiceRequest open(
            ItService itService,
            RequestType type,
            RequestContent content,
            UserId reporter,
            @Nullable CustomerScope sharedWith);

    Optional<ServiceRequest> findByKey(RequestKey key);

    Optional<ServiceRequest> findById(RequestId id);

    void lock(Set<RequestId> ids);

    Optional<RequestKey> findMovedFrom(RequestKey old);

    ServiceRequest move(RequestId id, ItService to, RequestType type);

    List<ServiceRequest> findByKeys(List<RequestKey> keys);

    List<RequestKey> findOpenWithTeamOfAnotherDepartment(ItServiceKey itService);

    List<ServiceRequest> findVisibleToCustomer(UserId customer);

    CustomerRequestPage findForCustomer(UserId customer, CustomerRequestFilter filter);

    List<ServiceRequest> findAwaitingApproval(UserId approver);

    List<ServiceRequest> findWithRepliesAwaitingApproval(Set<ItServiceKey> itServices, UserId except);

    List<ServiceRequest> findQueue(
            QueueFilter filter, UserId viewer, Set<ItServiceKey> closed, @Nullable Integer limit);

    boolean changeStatus(RequestId id, StatusId from, StatusId to);

    void assign(RequestId id, @Nullable UserId assignee);

    void assignTeam(RequestId id, @Nullable TeamId team);

    void share(RequestId id, @Nullable CustomerScope target);

    Map<UserId, Integer> openCountsByAssignee(Set<UserId> people);

    void changePriority(RequestId id, Priority priority);

    void replaceLabels(RequestId id, Labels labels);

    List<Label> labelsStartingWith(LabelPrefix prefix, Set<ItServiceKey> hidden, int limit);

    void touch(RequestId id);

    void addParticipant(RequestId request, UserId participant);

    void removeParticipant(RequestId request, UserId participant);

    List<ServiceRequest> findActiveInItServiceBetween(ItServiceKey itService, Instant from, Instant to);

    List<ServiceRequest> findCreatedUnderContract(ContractId contract, Instant from, Instant to);

    Set<String> findImportedKeys(ItServiceId itService);

    void importPast(ItService itService, WorkflowStatus from, WorkflowStatus closed, List<PastRequest> past);
}
