package com.example.backend.request.infrastructure;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.project.domain.ServiceProject;
import com.example.backend.request.application.ServiceRequests;
import com.example.backend.request.domain.Answer;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.ServiceRequest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcServiceRequests implements ServiceRequests {

    private static final String SELECT = """
            SELECT r.id, p.key AS project_key, r.number, r.request_type_id, r.request_type_name,
                   r.summary, r.details, r.answers, r.status, r.reporter_id, r.created_at
            FROM service_requests r
            JOIN service_projects p ON p.id = r.project_id
            """;

    private static final TypeReference<List<AnswerRow>> ANSWER_ROWS = new TypeReference<>() {};

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcServiceRequests(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private record AnswerRow(UUID fieldId, String label, String value) {}

    @Override
    public ServiceRequest open(ServiceProject project, RequestType type, RequestContent content, UserId reporter) {
        UUID id = jdbc.sql("""
                        WITH allocated AS (
                            UPDATE service_projects SET request_counter = request_counter + 1
                            WHERE id = :project
                            RETURNING request_counter
                        )
                        INSERT INTO service_requests
                            (project_id, number, request_type_id, request_type_name,
                             summary, details, answers, status, reporter_id)
                        SELECT :project, request_counter, :type, :typeName,
                               :summary, :details, CAST(:answers AS jsonb), :status, :reporter
                        FROM allocated
                        RETURNING id
                        """)
                .param("project", project.id().value())
                .param("type", type.id().value())
                .param("typeName", type.name())
                .param("summary", content.summary())
                .param("details", content.details())
                .param(
                        "answers",
                        json.writeValueAsString(content.answers().stream()
                                .map(answer -> new AnswerRow(answer.fieldId().value(), answer.label(), answer.value()))
                                .toList()))
                .param("status", RequestStatus.WAITING_FOR_SUPPORT.name())
                .param("reporter", reporter.value())
                .query(UUID.class)
                .single();
        return jdbc.sql(SELECT + "WHERE r.id = :id")
                .param("id", id)
                .query(this::map)
                .single();
    }

    @Override
    public Optional<ServiceRequest> findByKey(RequestKey key) {
        return jdbc.sql(SELECT + "WHERE p.key = :project AND r.number = :number")
                .param("project", key.project().value())
                .param("number", key.number())
                .query(this::map)
                .optional();
    }

    @Override
    public List<ServiceRequest> findByReporter(UserId reporter) {
        return jdbc.sql(SELECT + "WHERE r.reporter_id = :reporter ORDER BY r.created_at DESC, r.id DESC")
                .param("reporter", reporter.value())
                .query(this::map)
                .list();
    }

    private ServiceRequest map(ResultSet rs, int rowNum) throws SQLException {
        UUID typeId = rs.getObject("request_type_id", UUID.class);
        List<Answer> answers = json.readValue(rs.getString("answers"), ANSWER_ROWS).stream()
                .map(row -> new Answer(new FieldId(row.fieldId()), row.label(), row.value()))
                .toList();
        return new ServiceRequest(
                new RequestId(rs.getObject("id", UUID.class)),
                new RequestKey(new ProjectKey(rs.getString("project_key")), rs.getInt("number")),
                typeId == null ? null : new RequestTypeId(typeId),
                rs.getString("request_type_name"),
                new RequestContent(rs.getString("summary"), rs.getString("details"), answers),
                RequestStatus.valueOf(rs.getString("status")),
                new UserId(rs.getObject("reporter_id", UUID.class)),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
