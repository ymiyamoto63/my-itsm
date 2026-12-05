package com.example.backend.platform.supportdesk.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.supportdesk.application.EmailChannels;
import com.example.backend.platform.supportdesk.domain.EmailChannel;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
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
    public Optional<EmailChannel> find(SupportDeskKey supportDesk) {
        return jdbc.sql("""
                        SELECT c.address, c.request_type_id
                        FROM support_desk_email_channels c
                        JOIN support_desks p ON p.id = c.support_desk_id
                        WHERE p.key = :key
                        """)
                .param("key", supportDesk.value())
                .query((rs, rowNum) -> new EmailChannel(
                        new EmailAddress(rs.getString("address")),
                        new RequestTypeId(rs.getObject("request_type_id", UUID.class))))
                .optional();
    }

    @Override
    public Optional<SupportDeskKey> findSupportDeskReceiving(Collection<EmailAddress> addresses) {
        return jdbc.sql("""
                        SELECT p.key
                        FROM support_desk_email_channels c
                        JOIN support_desks p ON p.id = c.support_desk_id
                        WHERE c.address = ANY(:addresses)
                        ORDER BY p.key
                        LIMIT 1
                        """)
                .param("addresses", addresses.stream().map(EmailAddress::value).toArray(String[]::new))
                .query((rs, rowNum) -> new SupportDeskKey(rs.getString("key")))
                .optional();
    }

    @Override
    public void save(SupportDeskId supportDesk, EmailChannel channel) {
        try {
            jdbc.sql("""
                            INSERT INTO support_desk_email_channels (support_desk_id, address, request_type_id)
                            VALUES (:supportDesk, :address, :type)
                            ON CONFLICT (support_desk_id)
                            DO UPDATE SET address = EXCLUDED.address, request_type_id = EXCLUDED.request_type_id
                            """)
                    .param("supportDesk", supportDesk.value())
                    .param("address", channel.address().value())
                    .param("type", channel.requestTypeId().value())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new ConflictException(channel.address().value() + " already receives mail for another supportDesk");
        }
    }

    @Override
    public void delete(SupportDeskId supportDesk) {
        jdbc.sql("DELETE FROM support_desk_email_channels WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .update();
    }
}
