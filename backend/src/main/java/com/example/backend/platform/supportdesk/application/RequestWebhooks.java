package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.RequestWebhook;
import com.example.backend.platform.supportdesk.domain.RequestWebhookId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.List;
import java.util.Optional;

public interface RequestWebhooks {

    record Target(RequestWebhookId webhook, SupportDeskKey supportDesk, RequestTypeId requestType, UserId reporter) {}

    List<RequestWebhook> findBySupportDesk(SupportDeskId supportDesk);

    RequestWebhook insert(
            SupportDeskId supportDesk, String name, RequestTypeId requestType, UserId reporter, SecretToken secret);

    Optional<RequestWebhook> delete(SupportDeskId supportDesk, RequestWebhookId id);

    boolean usesRequestType(RequestTypeId requestType);

    Optional<Target> receive(SecretToken presented);
}
