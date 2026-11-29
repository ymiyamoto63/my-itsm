package com.example.backend.identity.application;

import com.example.backend.identity.domain.ApiToken;
import com.example.backend.identity.domain.SecretToken;

public record IssuedApiToken(ApiToken token, SecretToken secret) {}
