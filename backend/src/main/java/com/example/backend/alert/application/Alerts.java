package com.example.backend.alert.application;

import com.example.backend.alert.domain.Alert;
import com.example.backend.alert.domain.AlertId;
import com.example.backend.alert.domain.AlertIntegrationId;
import com.example.backend.alert.domain.AlertStatus;
import com.example.backend.alert.domain.DueEscalation;
import com.example.backend.alert.domain.IncomingAlert;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.request.domain.RequestId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Alerts {

    record Raised(Alert alert, boolean created) {}

    Raised raise(ProjectId project, AlertIntegrationId integration, IncomingAlert incoming, @Nullable UserId responder);

    Optional<Alert> closeFromSource(AlertIntegrationId integration, String alias);

    List<Alert> findByProject(ProjectId project, AlertStatus status, int limit);

    Optional<Alert> find(AlertId id);

    boolean acknowledge(AlertId id, UserId by);

    boolean close(AlertId id, UserId by);

    boolean linkRequest(AlertId id, RequestId request);

    List<DueEscalation> claimDueEscalations(Instant now);
}
