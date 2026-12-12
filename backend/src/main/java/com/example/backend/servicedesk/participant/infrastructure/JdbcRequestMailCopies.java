package com.example.backend.servicedesk.participant.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.servicedesk.participant.application.RequestMailCopies;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestMailCopies implements RequestMailCopies {

    private final JdbcClient jdbc;

    JdbcRequestMailCopies(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<EmailAddress> find(RequestId request) {
        return jdbc.sql("SELECT email FROM request_mail_copies WHERE request_id = :request ORDER BY added_at, email")
                .param("request", request.value())
                .query((rs, row) -> new EmailAddress(rs.getString("email")))
                .list();
    }

    @Override
    public void add(RequestId request, EmailAddress email) {
        jdbc.sql("""
                        INSERT INTO request_mail_copies (request_id, email)
                        VALUES (:request, :email)
                        ON CONFLICT DO NOTHING
                        """)
                .param("request", request.value())
                .param("email", email.value())
                .update();
    }

    @Override
    public boolean remove(RequestId request, EmailAddress email) {
        return jdbc.sql("DELETE FROM request_mail_copies WHERE request_id = :request AND email = :email")
                        .param("request", request.value())
                        .param("email", email.value())
                        .update()
                > 0;
    }
}
