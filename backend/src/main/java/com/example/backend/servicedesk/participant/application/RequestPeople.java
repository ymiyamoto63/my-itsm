package com.example.backend.servicedesk.participant.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.application.ParticipantRoster;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class RequestPeople {

    private final RequestPortal portal;
    private final ParticipantRoster participants;
    private final MailCopies mailCopies;
    private final Users users;

    public RequestPeople(RequestPortal portal, ParticipantRoster participants, MailCopies mailCopies, Users users) {
        this.portal = portal;
        this.participants = participants;
        this.mailCopies = mailCopies;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<RequestPerson> list(User viewer, RequestKey key) {
        return of(portal.get(viewer, key));
    }

    @Transactional
    public List<RequestPerson> add(User actor, RequestKey key, EmailAddress email) {
        Optional<UserAccount> account = users.findAccountByEmail(email);
        if (account.isPresent()) {
            List<Participant> now = participants.add(actor, key, account.get().user());
            return combined(now, mailCopies.of(portal.get(actor, key).id()));
        }
        ServiceRequest request = managedBy(actor, key);
        if (request.isImported()) {
            throw new ConflictException(key.value() + " is a record imported from a former system");
        }
        if (!mailCopies.mayReceive(email, mailCopies.domainsOfTheReporter(request))) {
            throw new InvalidInputException(
                    email.value() + " is not in a domain of the customer company of the reporter of " + key.value());
        }
        List<EmailAddress> current = mailCopies.of(request.id());
        if (!current.contains(email) && current.size() >= MailCopies.MAX_COPIES) {
            throw new InvalidInputException("a request is copied to at most " + MailCopies.MAX_COPIES + " addresses");
        }
        mailCopies.add(request.id(), email);
        return of(request);
    }

    @Transactional
    public List<RequestPerson> removeAccount(User actor, RequestKey key, UserId removed) {
        List<Participant> now = participants.remove(actor, key, removed);
        return actor.id().equals(removed) && !actor.role().isStaff()
                ? List.of()
                : combined(now, mailCopies.of(portal.get(actor, key).id()));
    }

    @Transactional
    public List<RequestPerson> removeAddress(User actor, RequestKey key, EmailAddress email) {
        ServiceRequest request = managedBy(actor, key);
        if (!mailCopies.remove(request.id(), email)) {
            throw new NotFoundException(key.value() + " is not copied to " + email.value());
        }
        return of(request);
    }

    private List<RequestPerson> of(ServiceRequest request) {
        return combined(request.participants(), mailCopies.of(request.id()));
    }

    private static List<RequestPerson> combined(List<Participant> accounts, List<EmailAddress> addresses) {
        return Stream.concat(
                        accounts.stream().map(RequestPerson::of),
                        addresses.stream().map(RequestPerson::of))
                .toList();
    }

    private ServiceRequest managedBy(User actor, RequestKey key) {
        ServiceRequest request = portal.get(actor, key);
        if (!request.mayChoosePeopleBy(actor)) {
            throw new ForbiddenException("only the reporter and staff change the people of " + key.value());
        }
        return request;
    }
}
