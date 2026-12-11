package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountChanged;
import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.InvitationIssued;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.SetupPurpose;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class UserAdministration {

    public static final int SEARCH_LIMIT = 200;
    public static final int DISPLAY_NAME_LIMIT = 100;

    private final Users users;
    private final SetupLinks links;
    private final ApplicationEventPublisher events;

    public UserAdministration(Users users, SetupLinks links, ApplicationEventPublisher events) {
        this.users = users;
        this.links = links;
        this.events = events;
    }

    private static final String ADMINS_COME_FROM_THE_SYSTEM_DEPARTMENT =
            "admins are the leads of the system department; change them there";

    @Transactional(readOnly = true)
    public List<UserAccount> search(String text, @Nullable Role role) {
        return users.search(text.strip(), role, SEARCH_LIMIT);
    }

    @Transactional
    public Invitation invite(EmailAddress email, String displayName, Role role, User inviter) {
        String name = Text.required(displayName, "displayName", DISPLAY_NAME_LIMIT);
        if (role == Role.ADMIN) {
            throw new InvalidInputException(ADMINS_COME_FROM_THE_SYSTEM_DEPARTMENT);
        }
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
        Role before = account.user().role();
        if ((role != before && (role == Role.ADMIN || before == Role.ADMIN)) || (before == Role.ADMIN && !active)) {
            throw new InvalidInputException(ADMINS_COME_FROM_THE_SYSTEM_DEPARTMENT);
        }
        users.update(id, name, role);
        users.setDeactivated(id, !active);
        User changed = new User(id, account.user().email(), name, role);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("displayName", account.user().displayName(), name),
                new SettingChange("role", account.user().role().name(), role.name()),
                new SettingChange("active", String.valueOf(!account.deactivated()), String.valueOf(active)));
        if (!changes.isEmpty()) {
            events.publishEvent(new AccountChanged(actor, changed, changes));
        }
        return new UserAccount(changed, account.passwordHash(), !active);
    }

    private Invitation issueInvitation(UserAccount account, User inviter) {
        URI link = links.issue(account.user().id(), SetupPurpose.INVITATION);
        events.publishEvent(new InvitationIssued(account.user(), inviter, link));
        return new Invitation(account, link);
    }

    private UserAccount get(UserId id) {
        return users.findAccountById(id)
                .filter(account -> !id.isMigrationAccount())
                .orElseThrow(() -> new NotFoundException("no user " + id.value()));
    }
}
