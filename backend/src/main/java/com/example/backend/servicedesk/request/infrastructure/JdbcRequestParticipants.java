package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.application.RequestParticipants;
import com.example.backend.servicedesk.request.domain.RequestId;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestParticipants implements RequestParticipants {

    private final JdbcClient jdbc;

    JdbcRequestParticipants(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(RequestId request, UserId participant) {
        jdbc.sql("""
                        INSERT INTO request_participants (request_id, user_id)
                        VALUES (:request, :user)
                        ON CONFLICT DO NOTHING
                        """)
                .param("request", request.value())
                .param("user", participant.value())
                .update();
    }

    @Override
    public void remove(RequestId request, UserId participant) {
        jdbc.sql("DELETE FROM request_participants WHERE request_id = :request AND user_id = :user")
                .param("request", request.value())
                .param("user", participant.value())
                .update();
    }
}
