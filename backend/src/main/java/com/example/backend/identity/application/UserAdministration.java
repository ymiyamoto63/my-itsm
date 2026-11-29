package com.example.backend.identity.application;

import com.example.backend.identity.domain.AccountStatus;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.InvitationIssued;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.SetupToken;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.Text;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class UserAdministration {

    public static final int SEARCH_LIMIT = 200;
    private static final int DISPLAY_NAME_LIMIT = 100;

    private final Users users;
    private final PasswordSetups setups;
    private final ApplicationEventPublisher events;
    private final URI baseUrl;

    public UserAdministration(
            Users users,
            PasswordSetups setups,
            ApplicationEventPublisher events,
            @Value("${app.base-url}") URI baseUrl) {
        this.users = users;
        this.setups = setups;
        this.events = events;
        this.baseUrl = baseUrl;
    }

    @Transactional(readOnly = true)
    public List<UserAccount> search(String text, @Nullable Role role) {
        return users.search(text.strip(), role, SEARCH_LIMIT);
    }

    @Transactional
    public Invitation invite(EmailAddress email, String displayName, Role role, User inviter) {
        String name = Text.required(displayName, "displayName", DISPLAY_NAME_LIMIT);
        if (users.findAccountByEmail(email).isPresent()) {
            throw new ConflictException("a user with " + email.value() + " already exists");
        }
        User invited = users.insert(email, name, role);
        return issueInvitation(new UserAccount(invited, null, false), inviter);
    }

    @Transactional
    public Invitation resendInvitation(UserId id, User inviter) {
        UserAccount account = get(id);
        if (account.status() != AccountStatus.INVITED) {
            throw new ConflictException("only invited users who have not set a password can be invited again");
        }
        return issueInvitation(account, inviter);
    }

    @Transactional
    public UserAccount update(UserId id, String displayName, Role role, boolean active, User actor) {
        UserAccount account = get(id);
        String name = Text.required(displayName, "displayName", DISPLAY_NAME_LIMIT);
        if (account.user().id().equals(actor.id()) && (role != account.user().role() || !active)) {
            throw new InvalidInputException("you cannot change your own role or deactivate yourself");
        }
        users.update(id, name, role);
        users.setDeactivated(id, !active);
        return new UserAccount(new User(id, account.user().email(), name, role), account.passwordHash(), !active);
    }

    private Invitation issueInvitation(UserAccount account, User inviter) {
        SetupToken token = SetupToken.generate();
        setups.issue(account.user().id(), token);
        URI link = baseUrl.resolve("/account-setup/" + token.value());
        events.publishEvent(new InvitationIssued(account.user(), inviter, link));
        return new Invitation(account, link);
    }

    private UserAccount get(UserId id) {
        return users.findAccountById(id).orElseThrow(() -> new NotFoundException("no user " + id.value()));
    }
}
