package com.example.backend.integration.notification.infrastructure;

import com.example.backend.integration.notification.application.CustomerNoticeTemplates;
import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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
    public CustomerTemplates find(SupportDeskKey supportDesk) {
        Map<CustomerEvent, NoticeTemplate> customized = jdbc
                .sql("""
                        SELECT t.event, t.enabled, t.subject, t.body
                        FROM customer_notice_templates t
                        JOIN support_desks p ON p.id = t.support_desk_id
                        WHERE p.key = :supportDesk
                        """)
                .param("supportDesk", supportDesk.value())
                .query((rs, row) -> Map.entry(
                        CustomerEvent.valueOf(rs.getString("event")),
                        new NoticeTemplate(rs.getBoolean("enabled"), rs.getString("subject"), rs.getString("body"))))
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        return new CustomerTemplates(customized);
    }

    @Override
    public void save(SupportDeskKey supportDesk, CustomerEvent event, NoticeTemplate template) {
        jdbc.sql("""
                        INSERT INTO customer_notice_templates (support_desk_id, event, enabled, subject, body)
                        SELECT id, :event, :enabled, :subject, :body FROM support_desks WHERE key = :supportDesk
                        ON CONFLICT (support_desk_id, event) DO UPDATE
                        SET enabled = EXCLUDED.enabled, subject = EXCLUDED.subject, body = EXCLUDED.body
                        """)
                .param("supportDesk", supportDesk.value())
                .param("event", event.name())
                .param("enabled", template.enabled())
                .param("subject", template.subject())
                .param("body", template.body())
                .update();
    }

    @Override
    public void reset(SupportDeskKey supportDesk, CustomerEvent event) {
        jdbc.sql("""
                        DELETE FROM customer_notice_templates
                        WHERE event = :event AND support_desk_id = (SELECT id FROM support_desks WHERE key = :supportDesk)
                        """)
                .param("supportDesk", supportDesk.value())
                .param("event", event.name())
                .update();
    }
}
