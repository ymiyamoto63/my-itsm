package com.example.backend.servicedesk.bulk.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.bulk.domain.BulkChange;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class BulkEditor {

    public static final int MAX_REQUESTS = 50;

    private final RequestChanges changes;
    private final AgentScope scope;

    public BulkEditor(RequestChanges changes, AgentScope scope) {
        this.changes = changes;
        this.scope = scope;
    }

    public record Outcome(List<RequestKey> updated, List<RequestKey> skipped) {}

    @Transactional
    public Outcome apply(User actor, List<RequestKey> keys, BulkChange change) {
        List<RequestKey> distinct = keys.stream().distinct().toList();
        if (distinct.isEmpty() || distinct.size() > MAX_REQUESTS) {
            throw new InvalidInputException("choose 1 to " + MAX_REQUESTS + " requests");
        }
        Set<ItServiceKey> closed = scope.closedTo(actor);
        distinct.stream()
                .filter(key -> closed.contains(key.itService()))
                .findFirst()
                .ifPresent(key -> {
                    throw new NotFoundException("no request " + key.value());
                });
        List<ServiceRequest> requests = distinct.stream().map(changes::get).toList();
        List<RequestKey> updated = new ArrayList<>();
        List<RequestKey> skipped = new ArrayList<>();
        for (ServiceRequest request : requests) {
            if (applyTo(actor, request, change)) {
                updated.add(request.key());
            } else {
                skipped.add(request.key());
            }
        }
        return new Outcome(updated, skipped);
    }

    private boolean applyTo(User actor, ServiceRequest request, BulkChange change) {
        if (request.isImported()) {
            return false;
        }
        switch (change) {
            case BulkChange.Assign assign -> changes.assign(request.key(), Actor.of(actor), assign.assignee());
            case BulkChange.Prioritize prioritize ->
                changes.changePriority(request.key(), Actor.of(actor), prioritize.priority());
            case BulkChange.Move move -> {
                Optional<WorkflowStatus> next = request.nextStatuses().stream()
                        .filter(status -> status.name().equals(move.statusName()))
                        .findFirst();
                if (next.isEmpty() || changes.heldOpen(request, next.get())) {
                    return false;
                }
                changes.moveTo(request.key(), Actor.of(actor), next.get().id());
            }
            case BulkChange.AddLabel(Label label) -> {
                if (!request.labels().accepts(label)) {
                    return false;
                }
                changes.changeLabels(
                        request.key(), Actor.of(actor), request.labels().with(label));
            }
        }
        return true;
    }
}
