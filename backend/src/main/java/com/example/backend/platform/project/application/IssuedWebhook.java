package com.example.backend.platform.project.application;

import com.example.backend.platform.project.domain.RequestWebhook;
import java.net.URI;

public record IssuedWebhook(RequestWebhook webhook, URI url) {}
