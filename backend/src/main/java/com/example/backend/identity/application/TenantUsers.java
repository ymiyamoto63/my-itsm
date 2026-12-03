package com.example.backend.identity.application;

import com.example.backend.identity.domain.AdministratorInvited;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.SetupPurpose;
import com.example.backend.identity.domain.User;
import com.example.backend.shared.application.OperatorOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.Text;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@OperatorOnly
public class TenantUsers {

    private final Users users;
    private final SetupLinks links;
    private final ApplicationEventPublisher events;

    public TenantUsers(Users users, SetupLinks links, ApplicationEventPublisher events) {
        this.users = users;
        this.links = links;
        this.events = events;
    }

    @Transactional
    public void inviteAdministrator(EmailAddress email, String displayName) {
        String name = Text.required(displayName, "displayName", UserAdministration.DISPLAY_NAME_LIMIT);
        if (users.anyoneSignedUpAs(Role.ADMIN)
                || users.findAccountByEmail(email).isPresent()) {
            throw new ConflictException(
                    "an operator invites an administrator only to a tenant without one, with a new address");
        }
        User invited = users.insert(email, name, Role.ADMIN);
        events.publishEvent(new AdministratorInvited(invited, links.issue(invited.id(), SetupPurpose.INVITATION)));
    }

    @Transactional(readOnly = true)
    public Map<Role, Long> countActiveByRole() {
        return users.countActiveByRole();
    }
}
