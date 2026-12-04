package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AccountStatus;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class SignedInUser implements UserDetails, CredentialsContainer {

    private final User user;
    private final boolean enabled;
    private final @Nullable String credentialStamp;
    private @Nullable String passwordHash;

    public SignedInUser(UserAccount account) {
        this.user = account.user();
        this.enabled = account.status() == AccountStatus.ACTIVE;
        this.passwordHash = account.passwordHash();
        this.credentialStamp = stampOf(account.passwordHash());
    }

    public boolean isStillValidFor(UserAccount account) {
        return account.status() == AccountStatus.ACTIVE
                && Objects.equals(credentialStamp, stampOf(account.passwordHash()));
    }

    private static @Nullable String stampOf(@Nullable String passwordHash) {
        return passwordHash == null ? null : new SecretToken(passwordHash).hash();
    }

    public User user() {
        return user;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()));
    }

    @Override
    public @Nullable String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return user.email().value();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }
}
