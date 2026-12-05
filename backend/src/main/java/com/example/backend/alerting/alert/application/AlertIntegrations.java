package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.List;
import java.util.Optional;

public interface AlertIntegrations {

    record Target(AlertIntegrationId integration, SupportDeskId supportDesk, SupportDeskKey key) {}

    List<AlertIntegration> findBySupportDesk(SupportDeskId supportDesk);

    AlertIntegration insert(SupportDeskId supportDesk, String name, SecretToken secret);

    Optional<AlertIntegration> delete(SupportDeskId supportDesk, AlertIntegrationId id);

    Optional<Target> receive(SecretToken presented);
}
