package com.example.backend.request.application;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class ParticipantRoster {

    public static final int MAX_PARTICIPANTS = 20;

    private final RequestPortal portal;
    private final RequestParticipants participants;
    private final Users users;
    private final ServiceAccountSelection serviceAccounts;

    public ParticipantRoster(
            RequestPortal portal,
            RequestParticipants participants,
            Users users,
            ServiceAccountSelection serviceAccounts) {
        this.portal = portal;
        this.participants = participants;
        this.users = users;
        this.serviceAccounts = serviceAccounts;
    }

    @Transactional
    public List<Participant> add(User actor, RequestKey key, EmailAddress email) {
        ServiceRequest request = managedBy(actor, key);
        User added = users.findAccountByEmail(email)
                .map(UserAccount::user)
                .orElseThrow(() -> new InvalidInputException("no user " + email.value()));
        if (added.role().isStaff()
                || request.isReportedBy(added)
                || !serviceAccounts.canSee(added, request.serviceAccount())) {
            throw new InvalidInputException(email.value() + " cannot take part in " + key.value());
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
