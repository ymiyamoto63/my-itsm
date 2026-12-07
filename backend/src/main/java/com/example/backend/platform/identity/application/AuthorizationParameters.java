package com.example.backend.platform.identity.application;

import org.jspecify.annotations.Nullable;

public record AuthorizationParameters(
        String clientId,
        String redirectUri,
        String responseType,
        String codeChallenge,
        String codeChallengeMethod,
        @Nullable String state) {}
