package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.SignUpPolicies;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSignUpPolicies implements SignUpPolicies {

    private final JdbcClient jdbc;

    JdbcSignUpPolicies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean customerSignUpOpen() {
        return jdbc.sql("SELECT customer_sign_up FROM sign_up_settings")
                .query(Boolean.class)
                .optional()
                .orElse(false);
    }

    @Override
    public void setCustomerSignUp(boolean open) {
        jdbc.sql("""
                        INSERT INTO sign_up_settings (customer_sign_up) VALUES (:open)
                        ON CONFLICT (id) DO UPDATE SET customer_sign_up = EXCLUDED.customer_sign_up
                        """).param("open", open).update();
    }
}
