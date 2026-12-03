package com.example.backend.operator.application;

import com.example.backend.identity.domain.SecretToken;
import com.example.backend.operator.domain.Operator;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class SignedInOperator implements UserDetails, CredentialsContainer {

    private final Operator operator;
    private final String credentialStamp;
    private @Nullable String passwordHash;

    public SignedInOperator(OperatorAccount account) {
        this.operator = account.operator();
        this.passwordHash = account.passwordHash();
        this.credentialStamp = new SecretToken(account.passwordHash()).hash();
    }

    public boolean isStillValidFor(OperatorAccount account) {
        return credentialStamp.equals(new SecretToken(account.passwordHash()).hash());
    }

    public Operator operator() {
        return operator;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_OPERATOR"));
    }

    @Override
    public @Nullable String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return operator.email().value();
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }
}
