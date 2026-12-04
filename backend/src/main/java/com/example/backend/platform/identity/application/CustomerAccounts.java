package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.SetupPurpose;
import com.example.backend.platform.identity.domain.SignUpRequested;
import com.example.backend.platform.identity.domain.User;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class CustomerAccounts {

    private final Users users;
    private final SignUpPolicies settings;
    private final SetupLinks links;
    private final ApplicationEventPublisher events;

    CustomerAccounts(Users users, SignUpPolicies settings, SetupLinks links, ApplicationEventPublisher events) {
        this.users = users;
        this.settings = settings;
        this.links = links;
        this.events = events;
    }

    @CanIgnoreReturnValue
    public Optional<User> registerIfOpen(EmailAddress email, String displayName) {
        if (!settings.customerSignUpOpen()) {
            return Optional.empty();
        }
        User created = users.insert(email, displayName, Role.CUSTOMER);
        events.publishEvent(new SignUpRequested(created, links.issue(created.id(), SetupPurpose.SIGN_UP)));
        return Optional.of(created);
    }
}
