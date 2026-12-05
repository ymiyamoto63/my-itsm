package com.example.backend.platform.itservice.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.itservice.application.EmailChannels;
import com.example.backend.platform.itservice.domain.EmailChannel;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.shared.domain.ConflictException;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcEmailChannels implements EmailChannels {

    private final JdbcClient jdbc;

    JdbcEmailChannels(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<EmailChannel> find(ItServiceKey itService) {
        return jdbc.sql("""
                        SELECT c.address, c.request_type_id
                        FROM service_email_channels c
                        JOIN services p ON p.id = c.service_id
                        WHERE p.key = :key
                        """)
                .param("key", itService.value())
                .query((rs, rowNum) -> new EmailChannel(
                        new EmailAddress(rs.getString("address")),
                        new RequestTypeId(rs.getObject("request_type_id", UUID.class))))
                .optional();
    }

    @Override
    public Optional<ItServiceKey> findItServiceReceiving(Collection<EmailAddress> addresses) {
        return jdbc.sql("""
                        SELECT p.key
                        FROM service_email_channels c
                        JOIN services p ON p.id = c.service_id
                        WHERE c.address = ANY(:addresses)
                        ORDER BY p.key
                        LIMIT 1
                        """)
                .param("addresses", addresses.stream().map(EmailAddress::value).toArray(String[]::new))
                .query((rs, rowNum) -> new ItServiceKey(rs.getString("key")))
                .optional();
    }

    @Override
    public void save(ItServiceId itService, EmailChannel channel) {
        try {
            jdbc.sql("""
                            INSERT INTO service_email_channels (service_id, address, request_type_id)
                            VALUES (:itService, :address, :type)
                            ON CONFLICT (service_id)
                            DO UPDATE SET address = EXCLUDED.address, request_type_id = EXCLUDED.request_type_id
                            """)
                    .param("itService", itService.value())
                    .param("address", channel.address().value())
                    .param("type", channel.requestTypeId().value())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new ConflictException(channel.address().value() + " already receives mail for another itService");
        }
    }

    @Override
    public void delete(ItServiceId itService) {
        jdbc.sql("DELETE FROM service_email_channels WHERE service_id = :itService")
                .param("itService", itService.value())
                .update();
    }
}
