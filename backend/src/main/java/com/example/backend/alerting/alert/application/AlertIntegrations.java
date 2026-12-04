package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import java.util.List;
import java.util.Optional;

public interface AlertIntegrations {

    record Target(AlertIntegrationId integration, ProjectId project, ProjectKey key) {}

    List<AlertIntegration> findByProject(ProjectId project);

    AlertIntegration insert(ProjectId project, String name, SecretToken secret);

    Optional<AlertIntegration> delete(ProjectId project, AlertIntegrationId id);

    Optional<Target> receive(SecretToken presented);
}
