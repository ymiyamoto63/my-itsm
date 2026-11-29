package com.example.backend.identity.application;

import com.example.backend.identity.domain.AccountStatus;
import com.example.backend.identity.domain.User;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class SignedInUser implements UserDetails, CredentialsContainer {

    private final User user;
    private final boolean enabled;
    private @Nullable String passwordHash;

    public SignedInUser(UserAccount account) {
        this.user = account.user();
        this.enabled = account.status() == AccountStatus.ACTIVE;
        this.passwordHash = account.passwordHash();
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
