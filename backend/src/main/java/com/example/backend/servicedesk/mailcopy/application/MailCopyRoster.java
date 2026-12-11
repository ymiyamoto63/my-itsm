package com.example.backend.servicedesk.mailcopy.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.application.RequestPortal;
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
public class MailCopyRoster {

    private final RequestPortal portal;
    private final MailCopies mailCopies;
    private final Users users;

    public MailCopyRoster(RequestPortal portal, MailCopies mailCopies, Users users) {
        this.portal = portal;
        this.mailCopies = mailCopies;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<EmailAddress> list(User viewer, RequestKey key) {
        return mailCopies.of(portal.get(viewer, key).id());
    }

    @Transactional
    public List<EmailAddress> add(User actor, RequestKey key, EmailAddress email) {
        ServiceRequest request = managedBy(actor, key);
        if (request.isImported()) {
            throw new ConflictException(key.value() + " is a record imported from a former system");
        }
        if (users.findAccountByEmail(email).isPresent()) {
            throw new InvalidInputException(email.value() + " has an account; add them as a participant");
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
        return mailCopies.of(request.id());
    }

    @Transactional
    public List<EmailAddress> remove(User actor, RequestKey key, EmailAddress email) {
        ServiceRequest request = managedBy(actor, key);
        if (!mailCopies.remove(request.id(), email)) {
            throw new NotFoundException(key.value() + " is not copied to " + email.value());
        }
        return mailCopies.of(request.id());
    }

    private ServiceRequest managedBy(User actor, RequestKey key) {
        ServiceRequest request = portal.get(actor, key);
        if (!request.mayChoosePeopleBy(actor)) {
            throw new ForbiddenException("only the reporter and staff change the mail copies of " + key.value());
        }
        return request;
    }
}
