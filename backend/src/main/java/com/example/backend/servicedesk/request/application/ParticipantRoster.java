package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ParticipantRoster {

    private final RequestPortal portal;
    private final ServiceRequests requests;
    private final Organizations organizations;
    private final Users users;
    private final ItServiceReach reach;

    public ParticipantRoster(
            RequestPortal portal,
            ServiceRequests requests,
            Organizations organizations,
            Users users,
            ItServiceReach reach) {
        this.portal = portal;
        this.requests = requests;
        this.organizations = organizations;
        this.users = users;
        this.reach = reach;
    }

    @Transactional
    public List<Participant> add(User actor, RequestKey key, EmailAddress email) {
        ServiceRequest request = managedBy(actor, key);
        if (request.isImported()) {
            throw new ConflictException(key.value() + " is a record imported from a former system");
        }
        User added = users.findAccountByEmail(email)
                .map(UserAccount::user)
                .orElseThrow(() -> new InvalidInputException("no user " + email.value()));
        if (!request.mayTakePart(
                added,
                organizations.membershipsOf(request.reporter().id()),
                organizations.membershipsOf(added.id()),
                reach.admits(added, key.itService()))) {
            throw new InvalidInputException(email.value() + " cannot take part in " + key.value());
        }
        if (!request.participates(added) && !request.hasRoomForParticipants(1)) {
            throw new InvalidInputException(
                    "a request has at most " + ServiceRequest.MAX_PARTICIPANTS + " participants");
        }
        requests.addParticipant(request.id(), added.id());
        return portal.get(actor, key).participants();
    }

    @Transactional
    public List<Participant> remove(User actor, RequestKey key, UserId removed) {
        ServiceRequest request = portal.get(actor, key);
        if (!removed.equals(actor.id())) {
            requireManager(actor, request);
        }
        if (request.participants().stream()
                .noneMatch(participant -> participant.id().equals(removed))) {
            throw new NotFoundException("no participant " + removed.value() + " in " + key.value());
        }
        requests.removeParticipant(request.id(), removed);
        return actor.id().equals(removed) && !actor.role().isStaff()
                ? List.of()
                : portal.get(actor, key).participants();
    }

    private ServiceRequest managedBy(User actor, RequestKey key) {
        ServiceRequest request = portal.get(actor, key);
        requireManager(actor, request);
        return request;
    }

    private static void requireManager(User actor, ServiceRequest request) {
        if (!actor.role().isStaff() && !request.isReportedBy(actor)) {
            throw new ForbiddenException("only the reporter and staff change the participants of "
                    + request.key().value());
        }
    }
}
