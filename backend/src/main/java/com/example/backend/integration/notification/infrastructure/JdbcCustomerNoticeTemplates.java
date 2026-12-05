package com.example.backend.integration.notification.infrastructure;

import com.example.backend.integration.notification.application.CustomerNoticeTemplates;
import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCustomerNoticeTemplates implements CustomerNoticeTemplates {

    private final JdbcClient jdbc;

    JdbcCustomerNoticeTemplates(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public CustomerTemplates find(ItServiceKey itService) {
        Map<CustomerEvent, NoticeTemplate> customized = jdbc
                .sql("""
                        SELECT t.event, t.enabled, t.subject, t.body
                        FROM customer_notice_templates t
                        JOIN services p ON p.id = t.service_id
                        WHERE p.key = :itService
                        """)
                .param("itService", itService.value())
                .query((rs, row) -> Map.entry(
                        CustomerEvent.valueOf(rs.getString("event")),
                        new NoticeTemplate(rs.getBoolean("enabled"), rs.getString("subject"), rs.getString("body"))))
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return new CustomerTemplates(customized);
    }

    @Override
    public void save(ItServiceKey itService, CustomerEvent event, NoticeTemplate template) {
        jdbc.sql("""
                        INSERT INTO customer_notice_templates (service_id, event, enabled, subject, body)
                        SELECT id, :event, :enabled, :subject, :body FROM services WHERE key = :itService
                        ON CONFLICT (service_id, event) DO UPDATE
                        SET enabled = EXCLUDED.enabled, subject = EXCLUDED.subject, body = EXCLUDED.body
                        """)
                .param("itService", itService.value())
                .param("event", event.name())
                .param("enabled", template.enabled())
                .param("subject", template.subject())
                .param("body", template.body())
                .update();
    }

    @Override
    public void reset(ItServiceKey itService, CustomerEvent event) {
        jdbc.sql("""
                        DELETE FROM customer_notice_templates
                        WHERE event = :event AND service_id = (SELECT id FROM services WHERE key = :itService)
                        """)
                .param("itService", itService.value())
                .param("event", event.name())
                .update();
    }
}
