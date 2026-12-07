package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.OAuthClientId;
import java.util.Optional;

public interface OAuthClients {

    OAuthClient insert(OAuthClient client);

    Optional<OAuthClient> find(OAuthClientId id);
}
