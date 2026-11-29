package com.example.backend.identity.application;

import com.example.backend.identity.domain.SecretToken;
import com.example.backend.identity.domain.SetupPurpose;
import com.example.backend.identity.domain.UserId;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class SetupLinks {

    private final PasswordSetups setups;
    private final URI baseUrl;

    SetupLinks(PasswordSetups setups, @Value("${app.base-url}") URI baseUrl) {
        this.setups = setups;
        this.baseUrl = baseUrl;
    }

    URI issue(UserId user, SetupPurpose purpose) {
        SecretToken token = SecretToken.generate();
        setups.issue(user, token, purpose.validity());
        return baseUrl.resolve("/account-setup/" + token.value());
    }
}
