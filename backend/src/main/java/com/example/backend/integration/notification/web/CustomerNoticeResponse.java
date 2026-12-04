package com.example.backend.integration.notification.web;

import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import java.util.Arrays;
import java.util.List;

record CustomerNoticeResponse(
        CustomerEvent event,
        boolean enabled,
        String subject,
        String body,
        boolean customized,
        List<String> placeholders) {

    static List<CustomerNoticeResponse> of(CustomerTemplates templates) {
        return Arrays.stream(CustomerEvent.values())
                .map(event -> {
                    NoticeTemplate template = templates.of(event);
                    return new CustomerNoticeResponse(
                            event,
                            template.enabled(),
                            template.subject(),
                            template.body(),
                            templates.isCustomized(event),
                            event.placeholders());
                })
                .toList();
    }
}
