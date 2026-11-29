package com.example.backend.identity.infrastructure;

import com.example.backend.identity.application.SiteSettings;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSiteSettings implements SiteSettings {

    private final JdbcClient jdbc;

    JdbcSiteSettings(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean customerSignUpOpen() {
        return jdbc.sql("SELECT customer_sign_up FROM site_settings")
                .query(Boolean.class)
                .single();
    }

    @Override
    public void setCustomerSignUp(boolean open) {
        jdbc.sql("UPDATE site_settings SET customer_sign_up = :open")
                .param("open", open)
                .update();
    }
}
