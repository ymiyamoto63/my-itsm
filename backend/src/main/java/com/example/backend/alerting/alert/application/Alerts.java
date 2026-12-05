package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.Alert;
import com.example.backend.alerting.alert.domain.AlertId;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.alerting.alert.domain.AlertStatus;
import com.example.backend.alerting.alert.domain.DueEscalation;
import com.example.backend.alerting.alert.domain.IncomingAlert;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Alerts {

    record Raised(Alert alert, boolean created) {}

    Raised raise(AlertIntegrations.Target target, IncomingAlert incoming, @Nullable UserId responder);

    Optional<Alert> closeFromSource(AlertIntegrationId integration, String alias);

    List<Alert> findBySupportDesk(SupportDeskId supportDesk, AlertStatus status, int limit);

    Optional<Alert> find(AlertId id);

    boolean acknowledge(AlertId id, UserId by);

    boolean close(AlertId id, UserId by);

    boolean linkRequest(AlertId id, RequestId request);

    List<DueEscalation> claimDueEscalations(Instant now);
}
