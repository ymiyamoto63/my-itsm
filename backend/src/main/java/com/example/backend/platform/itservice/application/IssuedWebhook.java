package com.example.backend.platform.itservice.application;

import com.example.backend.platform.itservice.domain.RequestWebhook;
import java.net.URI;

public record IssuedWebhook(RequestWebhook webhook, URI url) {}
