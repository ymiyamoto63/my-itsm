package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ParticipantRoster {

    public static final int MAX_PARTICIPANTS = 20;

    private final RequestPortal portal;
    private final RequestParticipants participants;
    private final Users users;
    private final ItServiceReach reach;
    private final Organizations organizations;

    public ParticipantRoster(
            RequestPortal portal,
            RequestParticipants participants,
            Users users,
            ItServiceReach reach,
            Organizations organizations) {
        this.portal = portal;
        this.participants = participants;
        this.users = users;
        this.reach = reach;
        this.organizations = organizations;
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
        if (added.role().isStaff() || request.isReportedBy(added) || !reach.admits(added, key.itService())) {
            throw new InvalidInputException(email.value() + " cannot take part in " + key.value());
        }
        if (!sharesACompany(request.reporter().id(), added.id())) {
            throw new InvalidInputException(
                    email.value() + " belongs to another customer company than the reporter of " + key.value());
        }
        if (!request.participates(added) && request.participants().size() >= MAX_PARTICIPANTS) {
            throw new InvalidInputException("a request has at most " + MAX_PARTICIPANTS + " participants");
        }
        participants.add(request.id(), added.id());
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
        participants.remove(request.id(), removed);
        return actor.id().equals(removed) && !actor.role().isStaff()
                ? List.of()
                : portal.get(actor, key).participants();
    }

    private boolean sharesACompany(UserId reporter, UserId added) {
        Set<CustomerCompanyId> reporterCompanies =
                organizations.membershipsOf(reporter).companies();
        return organizations.membershipsOf(added).companies().stream().anyMatch(reporterCompanies::contains);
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
