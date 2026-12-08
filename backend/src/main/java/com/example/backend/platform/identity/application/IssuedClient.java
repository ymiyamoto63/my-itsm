package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.OAuthClient;
import com.example.backend.platform.identity.domain.SecretToken;
import org.jspecify.annotations.Nullable;

public record IssuedClient(OAuthClient client, @Nullable SecretToken secret) {}
