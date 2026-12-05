package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.itservice.domain.ItServiceKey;

public interface CustomerNoticeTemplates {

    CustomerTemplates find(ItServiceKey itService);

    void save(ItServiceKey itService, CustomerEvent event, NoticeTemplate template);

    void reset(ItServiceKey itService, CustomerEvent event);
}
