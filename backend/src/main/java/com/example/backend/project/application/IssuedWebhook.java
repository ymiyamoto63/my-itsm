package com.example.backend.project.application;

import com.example.backend.identity.domain.SecretToken;
import com.example.backend.project.domain.RequestWebhook;

public record IssuedWebhook(RequestWebhook webhook, SecretToken secret) {}
