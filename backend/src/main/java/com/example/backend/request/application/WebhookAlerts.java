package com.example.backend.request.application;

import com.example.backend.project.domain.RequestWebhookId;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import java.util.Optional;

public interface WebhookAlerts {

    Optional<RequestKey> find(RequestWebhookId webhook, String key);

    void link(RequestWebhookId webhook, String key, RequestId request);
}
