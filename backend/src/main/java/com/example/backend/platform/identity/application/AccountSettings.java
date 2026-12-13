package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.CredentialChange;
import com.example.backend.platform.identity.domain.CredentialChanged;
import com.example.backend.platform.identity.domain.NewPassword;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class AccountSettings {

    private static final Logger LOG = LoggerFactory.getLogger(AccountSettings.class);

    private final Users users;
    private final PasswordEncoder encoder;
    private final ApiTokens tokens;
    private final ApplicationEventPublisher events;

    public AccountSettings(Users users, PasswordEncoder encoder, ApiTokens tokens, ApplicationEventPublisher events) {
        this.users = users;
        this.encoder = encoder;
        this.tokens = tokens;
        this.events = events;
    }

    @Transactional
    public User rename(User user, String displayName) {
        String name = Text.required(displayName, "displayName", UserAdministration.DISPLAY_NAME_LIMIT);
        users.update(user.id(), name, user.role());
        return new User(user.id(), user.email(), name, user.role());
    }

    @Transactional
    public UserAccount changePassword(
            User user, String currentPassword, NewPassword password, boolean revokingApiTokens) {
        String hash =
                users.findAccountById(user.id()).map(UserAccount::passwordHash).orElseThrow();
        if (!encoder.matches(currentPassword, hash)) {
            throw new InvalidInputException("the current password is wrong");
        }
        users.setPasswordHash(user.id(), encoder.encode(password.value()));
        if (revokingApiTokens) {
            tokens.deleteAll(user.id());
            LOG.info(
                    "API_TOKEN_REVOKED all of {} with the password change",
                    user.id().value());
        }
        events.publishEvent(new CredentialChanged(
                user,
                CredentialChange.PASSWORD_CHANGED,
                List.of(new SettingChange("apiTokensRevoked", "", String.valueOf(revokingApiTokens)))));
        return users.findAccountById(user.id()).orElseThrow();
    }
}
