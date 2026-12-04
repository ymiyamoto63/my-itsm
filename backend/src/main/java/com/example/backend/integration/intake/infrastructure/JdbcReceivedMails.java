package com.example.backend.integration.intake.infrastructure;

import com.example.backend.integration.intake.application.ReceivedMails;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcReceivedMails implements ReceivedMails {

    private final JdbcClient jdbc;

    JdbcReceivedMails(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean markReceived(String messageId) {
        return jdbc.sql("INSERT INTO received_mails (message_id) VALUES (:id) ON CONFLICT DO NOTHING")
                        .param("id", messageId)
                        .update()
                == 1;
    }
}
