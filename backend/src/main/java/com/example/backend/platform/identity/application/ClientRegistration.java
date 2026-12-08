package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.OAuthClientId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.shared.application.Anyone;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class ClientRegistration {

    private final OAuthClients clients;

    public ClientRegistration(OAuthClients clients) {
        this.clients = clients;
    }

    @Transactional
    public OAuthClient register(@Nullable String name, List<String> redirectUris) {
        return clients.insert(new OAuthClient(
                new OAuthClientId(SecretToken.generate().value()),
                OAuthClient.nameOf(name),
                OAuthClient.redirectUrisOf(redirectUris)));
    }
}
