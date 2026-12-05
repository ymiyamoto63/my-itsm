package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.supportdesk.domain.RequestWebhook;
import java.net.URI;

public record IssuedWebhook(RequestWebhook webhook, URI url) {}
