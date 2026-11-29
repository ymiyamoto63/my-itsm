package com.example.backend.alert.application;

import com.example.backend.alert.domain.AlertIntegration;
import com.example.backend.alert.domain.AlertIntegrationId;
import com.example.backend.identity.domain.SecretToken;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import java.util.List;
import java.util.Optional;

public interface AlertIntegrations {

    record Target(AlertIntegrationId integration, ProjectId project, ProjectKey key) {}

    List<AlertIntegration> findByProject(ProjectId project);

    AlertIntegration insert(ProjectId project, String name, UserId createdBy, SecretToken secret);

    Optional<AlertIntegration> delete(ProjectId project, AlertIntegrationId id);

    Optional<Target> receive(SecretToken presented);
}
