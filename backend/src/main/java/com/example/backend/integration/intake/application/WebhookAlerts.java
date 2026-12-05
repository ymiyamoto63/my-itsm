package com.example.backend.integration.intake.application;

import com.example.backend.platform.supportdesk.domain.RequestWebhookId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.Optional;

public interface WebhookAlerts {

    Optional<RequestKey> find(RequestWebhookId webhook, String key);

    void link(RequestWebhookId webhook, String key, RequestId request);
}
