package com.example.backend.integration.intake.infrastructure;

import com.example.backend.integration.intake.application.WebhookAlerts;
import com.example.backend.platform.supportdesk.domain.RequestWebhookId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcWebhookAlerts implements WebhookAlerts {

    private final JdbcClient jdbc;

    JdbcWebhookAlerts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<RequestKey> find(RequestWebhookId webhook, String key) {
        return jdbc.sql("""
                        SELECT p.key, r.number
                        FROM webhook_alerts a
                        JOIN service_requests r ON r.id = a.request_id
                        JOIN support_desks p ON p.id = r.support_desk_id
                        WHERE a.webhook_id = :webhook AND a.alert_key = :key
                        """)
                .param("webhook", webhook.value())
                .param("key", key)
                .query((rs, rowNum) -> new RequestKey(new SupportDeskKey(rs.getString("key")), rs.getInt("number")))
                .optional();
    }

    @Override
    public void link(RequestWebhookId webhook, String key, RequestId request) {
        jdbc.sql("""
                        INSERT INTO webhook_alerts (webhook_id, alert_key, request_id) VALUES (:webhook, :key, :request)
                        ON CONFLICT (webhook_id, alert_key) DO UPDATE SET request_id = EXCLUDED.request_id
                        """)
                .param("webhook", webhook.value())
                .param("key", key)
                .param("request", request.value())
                .update();
    }
}
