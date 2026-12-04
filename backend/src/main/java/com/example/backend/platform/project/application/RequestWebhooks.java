package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.project.domain.RequestWebhook;
import com.example.backend.platform.project.domain.RequestWebhookId;
import java.util.List;
import java.util.Optional;

public interface RequestWebhooks {

    record Target(RequestWebhookId webhook, ProjectKey project, RequestTypeId requestType, UserId reporter) {}

    List<RequestWebhook> findByProject(ProjectId project);

    RequestWebhook insert(
            ProjectId project, String name, RequestTypeId requestType, UserId reporter, SecretToken secret);

    Optional<RequestWebhook> delete(ProjectId project, RequestWebhookId id);

    boolean usesRequestType(RequestTypeId requestType);

    Optional<Target> receive(SecretToken presented);
}
