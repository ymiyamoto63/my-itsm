package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.InvitationIssued;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.SetupPurpose;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.net.URI;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class AccountInvitations {

    static final String ADMINS_COME_FROM_THE_SYSTEM_DEPARTMENT =
            "admins are the leads of the system department; change them there";

    private final Users users;
    private final SetupLinks links;
    private final ApplicationEventPublisher events;

    AccountInvitations(Users users, SetupLinks links, ApplicationEventPublisher events) {
        this.users = users;
        this.links = links;
        this.events = events;
    }

    public Invitation invite(EmailAddress email, String displayName, Role role, User inviter) {
        String name = Text.required(displayName, "displayName", UserAdministration.DISPLAY_NAME_LIMIT);
        if (role == Role.ADMIN) {
            throw new InvalidInputException(ADMINS_COME_FROM_THE_SYSTEM_DEPARTMENT);
        }
        if (users.findAccountByEmail(email).isPresent()) {
            throw new ConflictException("a user with " + email.value() + " already exists");
        }
        User invited = users.insert(email, name, role);
        return issue(new UserAccount(invited, null, false), inviter);
    }

    Invitation issue(UserAccount account, User inviter) {
        URI link = links.issue(account.user().id(), SetupPurpose.INVITATION);
        events.publishEvent(new InvitationIssued(account.user(), inviter, link));
        return new Invitation(account, link);
    }
}
