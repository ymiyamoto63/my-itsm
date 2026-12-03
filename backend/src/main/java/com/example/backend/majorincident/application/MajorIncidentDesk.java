package com.example.backend.majorincident.application;

import com.example.backend.affectedservice.application.AffectedServices;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.majorincident.domain.DeclaredIncident;
import com.example.backend.majorincident.domain.MajorIncident;
import com.example.backend.majorincident.domain.MajorIncidentDeclared;
import com.example.backend.majorincident.domain.ReviewDraft;
import com.example.backend.project.application.AgentScope;
import com.example.backend.project.domain.WorkCategory;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.servicecatalog.domain.ItService;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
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
    private final AffectedServices affectedServices;
    private final Users users;
    private final ServiceAccountSelection serviceAccounts;
    private final ApplicationEventPublisher events;

    public MajorIncidentDesk(
            RequestChanges changes,
            ServiceRequests requests,
            MajorIncidents incidents,
            AgentScope scope,
            AffectedServices affectedServices,
            Users users,
            ServiceAccountSelection serviceAccounts,
            ApplicationEventPublisher events) {
        this.changes = changes;
        this.requests = requests;
        this.incidents = incidents;
        this.scope = scope;
        this.affectedServices = affectedServices;
        this.users = users;
        this.serviceAccounts = serviceAccounts;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Optional<MajorIncident> of(RequestKey key) {
        return incidents.find(changes.get(key).id());
    }

    @Transactional(readOnly = true)
    public List<DeclaredIncident> latest(User viewer) {
        List<MajorIncident> found = incidents.findLatest(scope.closedTo(viewer), LIST_LIMIT);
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
        announce(request, actor);
        return incidents.find(request.id()).orElseThrow();
    }

    private void announce(ServiceRequest request, User actor) {
        List<ItService> services = affectedServices.servicesOf(request.key());
        Set<UserId> owners = services.stream()
                .map(ItService::owner)
                .filter(Objects::nonNull)
                .map(Participant::id)
                .collect(Collectors.toSet());
        Participant assignee = request.assignee();
        Set<UserId> recipients = users.findByRoles(Role.staff()).stream()
                .filter(user -> user.role() == Role.ADMIN
                        || owners.contains(user.id())
                        || (assignee != null && assignee.id().equals(user.id())))
                .filter(user -> !user.id().equals(actor.id()))
                .filter(user -> scope.handles(user, request.key().project()))
                .filter(user -> serviceAccounts.canSee(user, request.serviceAccount()))
                .map(User::id)
                .collect(Collectors.toSet());
        events.publishEvent(new MajorIncidentDeclared(
                request.key(),
                request.content().summary(),
                actor.displayName(),
                services.stream().map(service -> service.draft().name()).toList(),
                recipients));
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
