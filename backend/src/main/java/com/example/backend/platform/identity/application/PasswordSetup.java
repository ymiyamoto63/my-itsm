package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.NewPassword;
import com.example.backend.platform.identity.domain.PasswordResetRequested;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.SetupPurpose;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class PasswordSetup {

    private final Users users;
    private final PasswordSetups setups;
    private final PasswordEncoder encoder;
    private final SetupLinks links;
    private final ApplicationEventPublisher events;

    public PasswordSetup(
            Users users,
            PasswordSetups setups,
            PasswordEncoder encoder,
            SetupLinks links,
            ApplicationEventPublisher events) {
        this.users = users;
        this.setups = setups;
        this.encoder = encoder;
        this.links = links;
        this.events = events;
    }

    @Transactional
    public void requestReset(EmailAddress email) {
        users.findAccountByEmail(email)
                .filter(account -> account.status() != AccountStatus.DEACTIVATED)
                .ifPresent(account -> events.publishEvent(new PasswordResetRequested(
                        account.user(), links.issue(account.user().id(), SetupPurpose.PASSWORD_RESET))));
    }

    @Transactional(readOnly = true)
    public UserAccount find(SecretToken token) {
        return accountFor(token);
    }

    @Transactional
    public void complete(SecretToken token, NewPassword password) {
        UserAccount account = accountFor(token);
        users.setPasswordHash(account.user().id(), encoder.encode(password.value()));
        setups.clear(account.user().id());
    }

    private UserAccount accountFor(SecretToken token) {
        return setups.findUser(token)
                .flatMap(users::findAccountById)
                .filter(account -> account.status() != AccountStatus.DEACTIVATED)
                .orElseThrow(() -> new NotFoundException("the link is unknown or has expired"));
    }
}
