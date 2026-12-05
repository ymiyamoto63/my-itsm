package com.example.backend.platform.supportdesk.infrastructure;

import com.example.backend.platform.supportdesk.application.RequestTypes;
import com.example.backend.platform.supportdesk.domain.FieldDefinition;
import com.example.backend.platform.supportdesk.domain.FieldDraft;
import com.example.backend.platform.supportdesk.domain.FieldId;
import com.example.backend.platform.supportdesk.domain.FieldKind;
import com.example.backend.platform.supportdesk.domain.FormField;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeDraft;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.ShownWhen;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.shared.domain.ConflictException;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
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
    public List<RequestType> findBySupportDesk(SupportDeskId supportDesk) {
        return load("t.support_desk_id = :supportDesk", Map.of("supportDesk", supportDesk.value()));
    }

    @Override
    public Optional<RequestType> find(SupportDeskId supportDesk, RequestTypeId id) {
        return load(
                        "t.support_desk_id = :supportDesk AND t.id = :id",
                        Map.of("supportDesk", supportDesk.value(), "id", id.value()))
                .stream()
                .findFirst();
    }

    @Override
    public boolean isStandardChange(RequestTypeId id) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM request_types WHERE id = :id AND standard_change)")
                .param("id", id.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public RequestTypeId insert(SupportDeskId supportDesk, RequestTypeDraft draft) {
        UUID id;
        try {
            id = jdbc.sql("""
                                INSERT INTO request_types
                                        (support_desk_id, name, description, group_name, work_category, standard_change, position)
                                VALUES (:supportDesk, :name, :description, :group, :category, :standardChange,
                                        (SELECT coalesce(max(position) + 1, 0) FROM request_types WHERE support_desk_id = :supportDesk))
                                RETURNING id
                                """)
                    .param("supportDesk", supportDesk.value())
                    .param("name", draft.name())
                    .param("description", draft.description())
                    .param("group", draft.group())
                    .param("category", draft.workCategory().name())
                    .param("standardChange", draft.standardChange())
                    .query(UUID.class)
                    .single();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
        RequestTypeId requestType = new RequestTypeId(id);
        writeFields(requestType, draft.fields());
        return requestType;
    }

    @Override
    public void update(RequestTypeId id, RequestTypeDraft draft) {
        try {
            jdbc.sql("UPDATE request_types SET name = :name, description = :description, group_name = :group,"
                            + " work_category = :category, standard_change = :standardChange"
                            + " WHERE id = :id")
                    .param("name", draft.name())
                    .param("description", draft.description())
                    .param("group", draft.group())
                    .param("category", draft.workCategory().name())
                    .param("standardChange", draft.standardChange())
                    .param("id", id.value())
                    .update();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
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
            ShownWhen shownWhen = definition.shownWhen();
            JdbcClient.StatementSpec statement = fieldId == null
                    ? jdbc.sql("""
                                    INSERT INTO request_type_fields
                                        (request_type_id, label, kind, required, options, position,
                                         shown_when_position, shown_when_option)
                                    VALUES (:type, :label, :kind, :required, :options, :position,
                                            :shownWhenPosition, :shownWhenOption)
                                    """).param("type", requestType.value())
                    : jdbc.sql("""
                                    UPDATE request_type_fields
                                    SET label = :label, kind = :kind, required = :required,
                                        options = :options, position = :position,
                                        shown_when_position = :shownWhenPosition, shown_when_option = :shownWhenOption
                                    WHERE id = :id
                                    """).param("id", fieldId.value());
            statement
                    .param("label", definition.label())
                    .param("kind", definition.kind().name())
                    .param("required", definition.required())
                    .param("options", definition.options().toArray(String[]::new))
                    .param("position", position)
                    .param("shownWhenPosition", shownWhen == null ? null : shownWhen.field(), Types.INTEGER)
                    .param("shownWhenOption", shownWhen == null ? null : shownWhen.option(), Types.VARCHAR)
                    .update();
        }
    }

    private List<RequestType> load(String condition, Map<String, Object> params) {
        Map<UUID, Row> types = new LinkedHashMap<>();
        jdbc.sql("""
                        SELECT t.id, t.name, t.description, t.group_name, t.work_category, t.standard_change,
                               f.id AS field_id, f.label, f.kind, f.required, f.options,
                               f.shown_when_position, f.shown_when_option
                        FROM request_types t
                        LEFT JOIN request_type_fields f ON f.request_type_id = t.id
                        WHERE\s""" + condition + " ORDER BY t.position, t.id, f.position")
                .params(params)
                .query((ResultSet rs) -> {
                    UUID id = rs.getObject("id", UUID.class);
                    String name = rs.getString("name");
                    String description = rs.getString("description");
                    String group = rs.getString("group_name");
                    WorkCategory category = WorkCategory.valueOf(rs.getString("work_category"));
                    boolean standardChange = rs.getBoolean("standard_change");
                    Row row = types.computeIfAbsent(
                            id, key -> new Row(key, name, description, group, category, standardChange));
                    UUID fieldId = rs.getObject("field_id", UUID.class);
                    if (fieldId != null) {
                        row.fields.add(new FormField(
                                new FieldId(fieldId),
                                new FieldDefinition(
                                        rs.getString("label"),
                                        FieldKind.valueOf(rs.getString("kind")),
                                        rs.getBoolean("required"),
                                        options(rs.getArray("options")),
                                        shownWhen(rs))));
                    }
                });
        return types.values().stream()
                .map(row -> new RequestType(
                        new RequestTypeId(row.id),
                        row.name,
                        row.description,
                        row.group,
                        row.category,
                        row.standardChange,
                        row.fields))
                .toList();
    }

    private static ConflictException duplicateName(RequestTypeDraft draft) {
        return new ConflictException("request type " + draft.name() + " already exists in this supportDesk");
    }

    private static @Nullable ShownWhen shownWhen(ResultSet rs) throws SQLException {
        String option = rs.getString("shown_when_option");
        return option == null ? null : new ShownWhen(rs.getInt("shown_when_position"), option);
    }

    private static List<String> options(Array array) throws SQLException {
        return Arrays.stream((String[]) array.getArray()).toList();
    }

    private record Row(
            UUID id,
            String name,
            String description,
            String group,
            WorkCategory category,
            boolean standardChange,
            List<FormField> fields) {
        Row(UUID id, String name, String description, String group, WorkCategory category, boolean standardChange) {
            this(id, name, description, group, category, standardChange, new ArrayList<>());
        }
    }
}
