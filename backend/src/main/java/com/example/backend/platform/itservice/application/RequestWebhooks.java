package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.RequestWebhook;
import com.example.backend.platform.itservice.domain.RequestWebhookId;
import java.util.List;
import java.util.Optional;

public interface RequestWebhooks {

    record Target(RequestWebhookId webhook, ItServiceKey itService, RequestTypeId requestType, UserId reporter) {}

    List<RequestWebhook> findByItService(ItServiceId itService);

    RequestWebhook insert(
            ItServiceId itService, String name, RequestTypeId requestType, UserId reporter, SecretToken secret);

    Optional<RequestWebhook> delete(ItServiceId itService, RequestWebhookId id);

    boolean usesRequestType(RequestTypeId requestType);

    Optional<Target> receive(SecretToken presented);
}
