package com.example.backend.integration.assistant.infrastructure;

import com.example.backend.integration.assistant.application.AssistantSettingsStore;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAssistantSettings implements AssistantSettingsStore {

    private final JdbcClient jdbc;

    JdbcAssistantSettings(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean enabled() {
        return jdbc.sql("SELECT enabled FROM assistant_settings")
                .query(Boolean.class)
                .optional()
                .orElse(true);
    }

    @Override
    public void setEnabled(boolean enabled) {
        jdbc.sql("""
                        INSERT INTO assistant_settings (enabled) VALUES (:enabled)
                        ON CONFLICT (id) DO UPDATE SET enabled = EXCLUDED.enabled
                        """).param("enabled", enabled).update();
    }
}
