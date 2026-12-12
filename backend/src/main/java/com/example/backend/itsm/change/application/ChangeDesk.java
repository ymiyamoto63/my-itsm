package com.example.backend.itsm.change.application;

import com.example.backend.itsm.change.domain.ChangePlan;
import com.example.backend.itsm.change.domain.ChangeRecord;
import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.itsm.change.domain.ChangeReview;
import com.example.backend.itsm.change.domain.ChangeType;
import com.example.backend.itsm.change.domain.ScheduledChange;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.application.RequestTypes;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.RequestHistory;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ChangeDesk {

    private static final Duration LONGEST_SCHEDULE = Duration.ofDays(92);

    private final RequestChanges changes;
    private final RequestHistory history;
    private final ServiceRequests requests;
    private final AgentScope scope;
    private final RequestTypes requestTypes;
    private final ChangeRecords records;

    public ChangeDesk(
            RequestChanges changes,
            RequestHistory history,
            ServiceRequests requests,
            AgentScope scope,
            RequestTypes requestTypes,
            ChangeRecords records) {
        this.changes = changes;
        this.history = history;
        this.requests = requests;
        this.scope = scope;
        this.requestTypes = requestTypes;
        this.records = records;
    }

    @Transactional(readOnly = true)
    public Map<RequestId, ChangeResult> resultsOf(List<RequestId> changes) {
        return records.findResults(changes);
    }

    @Transactional(readOnly = true)
    public ChangeRecord recordOf(RequestKey key) {
        ServiceRequest change = change(key);
        ChangeRecord saved = records.find(change.id()).orElse(new ChangeRecord(ChangeType.NORMAL, null, "", null));
        return isStandard(change)
                ? new ChangeRecord(ChangeType.STANDARD, saved.plan(), saved.rollbackPlan(), saved.review())
                : saved;
    }

    @Transactional
    public ChangeRecord record(RequestKey key, ChangeRecord record, User actor) {
        ServiceRequest change = change(key);
        changes.requireEditable(change);
        if (isStandard(change) != (record.type() == ChangeType.STANDARD)) {
            throw new InvalidInputException("only a change of a standard change request type is a standard change");
        }
        ChangePlan before = records.find(change.id()).map(ChangeRecord::plan).orElse(null);
        records.save(change.id(), record);
        ChangePlan plan = record.plan();
        if (plan != null && !plan.equals(before)) {
            history.record(change, Actor.of(actor), new ActivityChange.ChangePlanned(plan.risk()));
        }
        return recordOf(key);
    }

    @Transactional(readOnly = true)
    public List<ScheduledChange> schedule(User viewer, Instant from, Instant to) {
        if (!to.isAfter(from) || Duration.between(from, to).compareTo(LONGEST_SCHEDULE) > 0) {
            throw new InvalidInputException("a schedule spans up to 92 days");
        }
        Map<RequestKey, ChangePlan> plans = records.findPlannedBetween(from, to);
        Set<ItServiceKey> closed = scope.closedTo(viewer);
        List<RequestKey> shown = plans.keySet().stream()
                .filter(key -> !closed.contains(key.itService()))
                .toList();
        return ScheduledChange.of(plans, requests.findByKeys(shown));
    }

    @Transactional
    public ChangeRecord review(RequestKey key, ChangeReview review) {
        ServiceRequest change = change(key);
        changes.requireEditable(change);
        if (change.status().category().isOpen()) {
            throw new ConflictException(key.value() + " is reviewed once it is resolved");
        }
        records.saveReview(change.id(), review);
        return recordOf(key);
    }

    private boolean isStandard(ServiceRequest change) {
        RequestTypeId type = change.requestTypeId();
        return type != null && requestTypes.isStandardChange(type);
    }

    private ServiceRequest change(RequestKey key) {
        ServiceRequest request = changes.get(key);
        if (request.workCategory() != WorkCategory.CHANGE) {
            throw new NotFoundException(key.value() + " is not a change");
        }
        return request;
    }
}
