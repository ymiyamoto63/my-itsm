package com.example.backend.project.application;

import com.example.backend.project.domain.RequestWebhook;
import java.net.URI;

public record IssuedWebhook(RequestWebhook webhook, URI url) {}
