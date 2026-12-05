package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;

public interface CustomerNoticeTemplates {

    CustomerTemplates find(SupportDeskKey supportDesk);

    void save(SupportDeskKey supportDesk, CustomerEvent event, NoticeTemplate template);

    void reset(SupportDeskKey supportDesk, CustomerEvent event);
}
