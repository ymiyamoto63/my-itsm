package com.example.backend.majorincident.application;

import com.example.backend.identity.domain.User;
import com.example.backend.majorincident.domain.DeclaredIncident;
import com.example.backend.majorincident.domain.MajorIncident;
import com.example.backend.majorincident.domain.ReviewDraft;
import com.example.backend.project.application.AgentScope;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class MajorIncidentDesk {

    public static final int LIST_LIMIT = 50;

    private final RequestChanges changes;
    private final ServiceRequests requests;
    private final MajorIncidents incidents;
    private final AgentScope scope;

    public MajorIncidentDesk(
            RequestChanges changes, ServiceRequests requests, MajorIncidents incidents, AgentScope scope) {
        this.changes = changes;
        this.requests = requests;
        this.incidents = incidents;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public Optional<MajorIncident> of(RequestKey key) {
        return incidents.find(changes.get(key).id());
    }

    @Transactional(readOnly = true)
    public List<DeclaredIncident> latest(User viewer) {
        Set<ProjectKey> closed = scope.closedTo(viewer);
        List<MajorIncident> found = incidents.findLatest(LIST_LIMIT).stream()
                .filter(incident -> !closed.contains(incident.request().project()))
                .toList();
        Map<RequestKey, ServiceRequest> byKey =
                requests.findByKeys(found.stream().map(MajorIncident::request).toList()).stream()
                        .collect(Collectors.toMap(ServiceRequest::key, Function.identity()));
        return found.stream()
                .flatMap(incident -> Optional.ofNullable(byKey.get(incident.request())).stream()
                        .map(request -> new DeclaredIncident(incident, request)))
                .toList();
    }

    @Transactional
    public MajorIncident declare(RequestKey key, User actor) {
        ServiceRequest request = changes.get(key);
        if (request.workCategory() != WorkCategory.INCIDENT) {
            throw new InvalidInputException("only an incident can be a major incident");
        }
        if (!request.status().category().isOpen()) {
            throw new InvalidInputException("a resolved incident cannot be declared major");
        }
        incidents.declare(request.id(), actor.id(), Instant.now());
        return incidents.find(request.id()).orElseThrow();
    }

    @Transactional
    public void withdraw(RequestKey key) {
        ServiceRequest request = changes.get(key);
        declared(request);
        incidents.withdraw(request.id());
    }

    @Transactional
    public MajorIncident review(RequestKey key, ReviewDraft draft, User actor) {
        ServiceRequest request = changes.get(key);
        declared(request);
        if (request.status().category().isOpen()) {
            throw new InvalidInputException("a major incident is reviewed after it is resolved");
        }
        incidents.review(request.id(), draft, actor.id(), Instant.now());
        return incidents.find(request.id()).orElseThrow();
    }

    private void declared(ServiceRequest request) {
        if (incidents.find(request.id()).isEmpty()) {
            throw new NotFoundException(request.key().value() + " is not a major incident");
        }
    }
}
