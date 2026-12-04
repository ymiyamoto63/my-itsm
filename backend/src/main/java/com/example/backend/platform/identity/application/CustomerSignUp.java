package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.PasswordResetRequested;
import com.example.backend.platform.identity.domain.SetupPurpose;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.Text;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class CustomerSignUp {

    private final Users users;
    private final SignUpPolicies settings;
    private final CustomerAccounts customers;
    private final SetupLinks links;
    private final ApplicationEventPublisher events;

    public CustomerSignUp(
            Users users,
            SignUpPolicies settings,
            CustomerAccounts customers,
            SetupLinks links,
            ApplicationEventPublisher events) {
        this.users = users;
        this.settings = settings;
        this.customers = customers;
        this.links = links;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public boolean isOpen() {
        return settings.customerSignUpOpen();
    }

    @Transactional
    public void signUp(EmailAddress email, String displayName) {
        if (!settings.customerSignUpOpen()) {
            throw new ForbiddenException("customers cannot sign up by themselves");
        }
        String name = Text.required(displayName, "displayName", UserAdministration.DISPLAY_NAME_LIMIT);
        Optional<UserAccount> existing = users.findAccountByEmail(email);
        if (existing.isEmpty()) {
            customers.registerIfOpen(email, name);
        } else if (existing.get().status() != AccountStatus.DEACTIVATED) {
            User user = existing.get().user();
            events.publishEvent(new PasswordResetRequested(user, links.issue(user.id(), SetupPurpose.PASSWORD_RESET)));
        }
    }
}
