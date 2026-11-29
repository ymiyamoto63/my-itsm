package com.example.backend.alert.application;

import com.example.backend.alert.domain.AlertIntegration;
import com.example.backend.identity.domain.SecretToken;

public record IssuedIntegration(AlertIntegration integration, SecretToken secret) {}
