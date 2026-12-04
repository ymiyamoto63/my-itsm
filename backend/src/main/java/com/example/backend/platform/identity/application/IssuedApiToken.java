package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.ApiToken;
import com.example.backend.platform.identity.domain.SecretToken;

public record IssuedApiToken(ApiToken token, SecretToken secret) {}
