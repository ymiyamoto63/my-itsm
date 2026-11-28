package com.example.backend.project.infrastructure;

import com.example.backend.project.application.RequestTypes;
import com.example.backend.project.domain.FieldDefinition;
import com.example.backend.project.domain.FieldDraft;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.FieldKind;
import com.example.backend.project.domain.FormField;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeDraft;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.NotFoundException;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestTypes implements RequestTypes {

    private final JdbcClient jdbc;

    JdbcRequestTypes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<RequestType> findByProject(ProjectId project) {
        return load("t.project_id = :project", Map.of("project", project.value()));
    }

    @Override
    public Optional<RequestType> find(ProjectId project, RequestTypeId id) {
        return load("t.project_id = :project AND t.id = :id", Map.of("project", project.value(), "id", id.value()))
                .stream()
                .findFirst();
    }

    @Override
    public RequestTypeId insert(ProjectId project, RequestTypeDraft draft) {
        UUID id = unique(
                draft,
                () -> jdbc.sql("""
                                INSERT INTO request_types (project_id, name, description, position)
                                VALUES (:project, :name, :description,
                                        (SELECT coalesce(max(position) + 1, 0) FROM request_types WHERE project_id = :project))
                                RETURNING id
                                """)
                        .param("project", project.value())
                        .param("name", draft.name())
                        .param("description", draft.description())
                        .query(UUID.class)
                        .single());
        RequestTypeId requestType = new RequestTypeId(id);
        writeFields(requestType, draft.fields());
        return requestType;
    }

    @Override
    public void update(RequestTypeId id, RequestTypeDraft draft) {
        int updated = unique(
                draft,
                () -> jdbc.sql("UPDATE request_types SET name = :name, description = :description WHERE id = :id")
                        .param("name", draft.name())
                        .param("description", draft.description())
                        .param("id", id.value())
                        .update());
        if (updated == 0) {
            throw new NotFoundException("no request type " + id.value());
        }
        writeFields(id, draft.fields());
    }

    @Override
    public void delete(RequestTypeId id) {
        jdbc.sql("DELETE FROM request_types WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    private void writeFields(RequestTypeId requestType, List<FieldDraft> fields) {
        List<UUID> kept = fields.stream()
                .map(FieldDraft::id)
                .filter(Objects::nonNull)
                .map(FieldId::value)
                .toList();
        jdbc.sql("DELETE FROM request_type_fields WHERE request_type_id = :type AND NOT (id = ANY(:kept))")
                .param("type", requestType.value())
                .param("kept", kept.toArray(UUID[]::new))
                .update();
        for (int position = 0; position < fields.size(); position++) {
            FieldDraft field = fields.get(position);
            FieldDefinition definition = field.definition();
            FieldId fieldId = field.id();
            JdbcClient.StatementSpec statement = fieldId == null
                    ? jdbc.sql("""
                                    INSERT INTO request_type_fields
                                        (request_type_id, label, kind, required, options, position)
                                    VALUES (:type, :label, :kind, :required, :options, :position)
                                    """).param("type", requestType.value())
                    : jdbc.sql("""
                                    UPDATE request_type_fields
                                    SET label = :label, kind = :kind, required = :required,
                                        options = :options, position = :position
                                    WHERE id = :id
                                    """).param("id", fieldId.value());
            statement
                    .param("label", definition.label())
                    .param("kind", definition.kind().name())
                    .param("required", definition.required())
                    .param("options", definition.options().toArray(String[]::new))
                    .param("position", position)
                    .update();
        }
    }

    private List<RequestType> load(String condition, Map<String, Object> params) {
        Map<UUID, Row> types = new LinkedHashMap<>();
        jdbc.sql("""
                        SELECT t.id, t.name, t.description,
                               f.id AS field_id, f.label, f.kind, f.required, f.options
                        FROM request_types t
                        LEFT JOIN request_type_fields f ON f.request_type_id = t.id
                        WHERE\s""" + condition + " ORDER BY t.position, t.id, f.position")
                .params(params)
                .query((ResultSet rs) -> {
                    UUID id = rs.getObject("id", UUID.class);
                    String name = rs.getString("name");
                    String description = rs.getString("description");
                    Row row = types.computeIfAbsent(id, key -> new Row(key, name, description));
                    UUID fieldId = rs.getObject("field_id", UUID.class);
                    if (fieldId != null) {
                        row.fields.add(new FormField(
                                new FieldId(fieldId),
                                new FieldDefinition(
                                        rs.getString("label"),
                                        FieldKind.valueOf(rs.getString("kind")),
                                        rs.getBoolean("required"),
                                        options(rs.getArray("options")))));
                    }
                });
        return types.values().stream()
                .map(row -> new RequestType(new RequestTypeId(row.id), row.name, row.description, row.fields))
                .toList();
    }

    private static <T> T unique(RequestTypeDraft draft, Supplier<T> write) {
        try {
            return write.get();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("request type " + draft.name() + " already exists in this project");
        }
    }

    private static List<String> options(Array array) throws SQLException {
        return Arrays.stream((String[]) array.getArray()).toList();
    }

    private record Row(UUID id, String name, String description, List<FormField> fields) {
        Row(UUID id, String name, String description) {
            this(id, name, description, new ArrayList<>());
        }
    }
}
