package com.example.backend.servicedesk.stafffield.infrastructure;

import com.example.backend.platform.project.domain.FieldKind;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.stafffield.application.StaffFields;
import com.example.backend.servicedesk.stafffield.domain.StaffAnswer;
import com.example.backend.servicedesk.stafffield.domain.StaffField;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldDraft;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcStaffFields implements StaffFields {

    private final JdbcClient jdbc;

    JdbcStaffFields(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<StaffField> findByProject(ProjectId project) {
        return jdbc.sql("""
                        SELECT id, label, kind, options FROM staff_fields
                        WHERE project_id = :project ORDER BY position
                        """)
                .param("project", project.value())
                .query((rs, row) -> field(rs))
                .list();
    }

    @Override
    public void replace(ProjectId project, List<StaffFieldDraft> fields) {
        UUID[] kept = fields.stream()
                .map(StaffFieldDraft::id)
                .filter(Objects::nonNull)
                .map(StaffFieldId::value)
                .toArray(UUID[]::new);
        jdbc.sql("DELETE FROM staff_fields WHERE project_id = :project AND NOT (id = ANY(:kept))")
                .param("project", project.value())
                .param("kept", kept)
                .update();
        for (int position = 0; position < fields.size(); position++) {
            StaffFieldDraft draft = fields.get(position);
            StaffFieldId id = draft.id();
            if (id == null) {
                insert(project, draft, position);
            } else {
                update(id, draft, position);
            }
        }
    }

    private void insert(ProjectId project, StaffFieldDraft draft, int position) {
        jdbc.sql("""
                        INSERT INTO staff_fields (project_id, label, kind, options, position)
                        VALUES (:project, :label, :kind, :options, :position)
                        """)
                .param("project", project.value())
                .param("label", draft.label())
                .param("kind", draft.kind().name())
                .param("options", draft.options().toArray(String[]::new))
                .param("position", position)
                .update();
    }

    private void update(StaffFieldId id, StaffFieldDraft draft, int position) {
        jdbc.sql("""
                        DELETE FROM staff_field_values v USING staff_fields f
                        WHERE v.field_id = f.id AND f.id = :id
                          AND (f.kind <> :kind
                               OR (:kind IN ('SELECT', 'MULTI_SELECT')
                                   AND NOT (string_to_array(v.value, E'\\n') <@ :options::text[])))
                        """)
                .param("id", id.value())
                .param("kind", draft.kind().name())
                .param("options", draft.options().toArray(String[]::new))
                .update();
        jdbc.sql("""
                        UPDATE staff_fields SET label = :label, kind = :kind, options = :options, position = :position
                        WHERE id = :id
                        """)
                .param("id", id.value())
                .param("label", draft.label())
                .param("kind", draft.kind().name())
                .param("options", draft.options().toArray(String[]::new))
                .param("position", position)
                .update();
    }

    @Override
    public List<StaffAnswer> answers(ProjectId project, RequestId request) {
        return jdbc.sql("""
                        SELECT f.id, f.label, f.kind, f.options, coalesce(v.value, '') AS value
                        FROM staff_fields f
                        LEFT JOIN staff_field_values v ON v.field_id = f.id AND v.request_id = :request
                        WHERE f.project_id = :project ORDER BY f.position
                        """)
                .param("project", project.value())
                .param("request", request.value())
                .query((rs, row) -> new StaffAnswer(field(rs), rs.getString("value")))
                .list();
    }

    @Override
    public void answer(RequestId request, StaffFieldId field, String value) {
        if (value.isEmpty()) {
            jdbc.sql("DELETE FROM staff_field_values WHERE request_id = :request AND field_id = :field")
                    .param("request", request.value())
                    .param("field", field.value())
                    .update();
            return;
        }
        jdbc.sql("""
                        INSERT INTO staff_field_values (request_id, field_id, value) VALUES (:request, :field, :value)
                        ON CONFLICT (request_id, field_id) DO UPDATE SET value = EXCLUDED.value
                        """)
                .param("request", request.value())
                .param("field", field.value())
                .param("value", value)
                .update();
    }

    private static StaffField field(ResultSet rs) throws SQLException {
        return new StaffField(
                new StaffFieldId(rs.getObject("id", UUID.class)),
                rs.getString("label"),
                FieldKind.valueOf(rs.getString("kind")),
                List.of((String[]) rs.getArray("options").getArray()));
    }
}
