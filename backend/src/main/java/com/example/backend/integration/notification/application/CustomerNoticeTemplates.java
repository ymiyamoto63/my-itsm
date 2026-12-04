package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.project.domain.ProjectKey;

public interface CustomerNoticeTemplates {

    CustomerTemplates find(ProjectKey project);

    void save(ProjectKey project, CustomerEvent event, NoticeTemplate template);

    void reset(ProjectKey project, CustomerEvent event);
}
