package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.OAuthClientId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.shared.application.Anyone;
import java.net.URI;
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
    public IssuedClient register(
            @Nullable String name, List<String> redirectUris, @Nullable String authenticationMethod) {
        String clientName = OAuthClient.nameOf(name);
        List<URI> uris = OAuthClient.redirectUrisOf(redirectUris);
        SecretToken secret = OAuthClient.isConfidential(authenticationMethod) ? SecretToken.generate() : null;
        OAuthClient client = clients.insert(new OAuthClient(
                new OAuthClientId(SecretToken.generate().value()),
                clientName,
                uris,
                secret == null ? null : secret.hash()));
        return new IssuedClient(client, secret);
    }
}
