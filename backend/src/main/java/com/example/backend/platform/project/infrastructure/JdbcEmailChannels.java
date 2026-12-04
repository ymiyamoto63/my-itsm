package com.example.backend.platform.project.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.project.application.EmailChannels;
import com.example.backend.platform.project.domain.EmailChannel;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestTypeId;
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
    public Optional<EmailChannel> find(ProjectKey project) {
        return jdbc.sql("""
                        SELECT c.address, c.request_type_id
                        FROM project_email_channels c
                        JOIN service_projects p ON p.id = c.project_id
                        WHERE p.key = :key
                        """)
                .param("key", project.value())
                .query((rs, rowNum) -> new EmailChannel(
                        new EmailAddress(rs.getString("address")),
                        new RequestTypeId(rs.getObject("request_type_id", UUID.class))))
                .optional();
    }

    @Override
    public Optional<ProjectKey> findProjectReceiving(Collection<EmailAddress> addresses) {
        return jdbc.sql("""
                        SELECT p.key
                        FROM project_email_channels c
                        JOIN service_projects p ON p.id = c.project_id
                        WHERE c.address = ANY(:addresses)
                        ORDER BY p.key
                        LIMIT 1
                        """)
                .param("addresses", addresses.stream().map(EmailAddress::value).toArray(String[]::new))
                .query((rs, rowNum) -> new ProjectKey(rs.getString("key")))
                .optional();
    }

    @Override
    public void save(ProjectId project, EmailChannel channel) {
        try {
            jdbc.sql("""
                            INSERT INTO project_email_channels (project_id, address, request_type_id)
                            VALUES (:project, :address, :type)
                            ON CONFLICT (project_id)
                            DO UPDATE SET address = EXCLUDED.address, request_type_id = EXCLUDED.request_type_id
                            """)
                    .param("project", project.value())
                    .param("address", channel.address().value())
                    .param("type", channel.requestTypeId().value())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new ConflictException(channel.address().value() + " already receives mail for another project");
        }
    }

    @Override
    public void delete(ProjectId project) {
        jdbc.sql("DELETE FROM project_email_channels WHERE project_id = :project")
                .param("project", project.value())
                .update();
    }
}
