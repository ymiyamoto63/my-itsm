package com.example.backend.automation.application;

import com.example.backend.automation.domain.WebhookEvent;
import java.net.URI;

public interface Webhooks {

    void post(URI url, WebhookEvent event);
}
