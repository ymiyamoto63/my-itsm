package com.example.backend.notification.application;

import com.example.backend.notification.domain.CustomerEvent;
import com.example.backend.notification.domain.CustomerTemplates;
import com.example.backend.notification.domain.NoticeTemplate;
import com.example.backend.project.domain.ProjectKey;

public interface CustomerNoticeTemplates {

    CustomerTemplates find(ProjectKey project);

    void save(ProjectKey project, CustomerEvent event, NoticeTemplate template);

    void reset(ProjectKey project, CustomerEvent event);
}
