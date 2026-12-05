package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.List;
import java.util.Optional;

public interface AlertIntegrations {

    record Target(AlertIntegrationId integration, ItServiceId itService, ItServiceKey key) {}

    List<AlertIntegration> findByItService(ItServiceId itService);

    AlertIntegration insert(ItServiceId itService, String name, SecretToken secret);

    Optional<AlertIntegration> delete(ItServiceId itService, AlertIntegrationId id);

    Optional<Target> receive(SecretToken presented);
}
