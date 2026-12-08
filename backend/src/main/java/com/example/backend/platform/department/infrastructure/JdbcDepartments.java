package com.example.backend.platform.department.infrastructure;

import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentDraft;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DepartmentMember;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.department.domain.PortalUrl;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcDepartments implements Departments {

    private static final String SELECT = "SELECT d.id, d.name, d.administers_system, d.portal_url FROM departments d";

    private record Row(
            UUID id,
            String name,
            boolean administersSystem,
            @Nullable String portalUrl) {}

    private final JdbcClient jdbc;

    JdbcDepartments(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Department> findAll() {
        return departments(jdbc.sql(SELECT + " ORDER BY lower(d.name)")
                .query((rs, rowNum) -> row(rs))
                .list());
    }

    @Override
    public Optional<Department> findById(DepartmentId id) {
        return departments(jdbc.sql(SELECT + " WHERE d.id = :id")
                        .param("id", id.value())
                        .query((rs, rowNum) -> row(rs))
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public Department insert(DepartmentDraft draft) {
        try {
            UUID id = jdbc.sql("INSERT INTO departments (name, portal_url) VALUES (:name, :portalUrl) RETURNING id")
                    .param("name", draft.name())
                    .param("portalUrl", portalUrlOf(draft))
                    .query(UUID.class)
                    .single();
            replaceMembers(id, draft);
            return findById(new DepartmentId(id)).orElseThrow();
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public Department update(DepartmentId id, DepartmentDraft draft) {
        try {
            jdbc.sql("UPDATE departments SET name = :name, portal_url = :portalUrl WHERE id = :id")
                    .param("id", id.value())
                    .param("name", draft.name())
                    .param("portalUrl", portalUrlOf(draft))
                    .update();
            replaceMembers(id.value(), draft);
            return findById(id).orElseThrow();
        } catch (DuplicateKeyException e) {
            throw nameTaken(draft);
        }
    }

    @Override
    public void delete(DepartmentId id) {
        try {
            jdbc.sql("DELETE FROM departments WHERE id = :id")
                    .param("id", id.value())
                    .update();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("department " + id.value() + " still owns services");
        }
    }

    private void replaceMembers(UUID department, DepartmentDraft draft) {
        jdbc.sql("DELETE FROM department_members WHERE department_id = :department")
                .param("department", department)
                .update();
        List<Map.Entry<UserId, DepartmentRole>> members =
                List.copyOf(draft.members().entrySet());
        jdbc.sql("""
                        INSERT INTO department_members (department_id, user_id, role)
                        SELECT :department, m.user_id, m.role FROM unnest(:users, :roles) AS m (user_id, role)
                        """)
                .param("department", department)
                .param(
                        "users",
                        members.stream().map(member -> member.getKey().value()).toArray(UUID[]::new))
                .param(
                        "roles",
                        members.stream().map(member -> member.getValue().name()).toArray(String[]::new))
                .update();
    }

    private List<Department> departments(List<Row> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<DepartmentMember>> members = jdbc
                .sql("""
                        SELECT m.department_id, m.role, u.id, u.display_name
                        FROM department_members m JOIN users u ON u.id = m.user_id
                        WHERE m.department_id = ANY(:departments)
                        ORDER BY u.display_name, u.id
                        """)
                .param("departments", rows.stream().map(Row::id).toArray(UUID[]::new))
                .query((rs, rowNum) -> Map.entry(
                        rs.getObject("department_id", UUID.class),
                        new DepartmentMember(
                                new Participant(
                                        new UserId(rs.getObject("id", UUID.class)), rs.getString("display_name")),
                                DepartmentRole.valueOf(rs.getString("role")))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return rows.stream()
                .map(row -> new Department(
                        new DepartmentId(row.id()),
                        row.name(),
                        row.administersSystem(),
                        row.portalUrl() == null ? null : new PortalUrl(row.portalUrl()),
                        members.getOrDefault(row.id(), List.of())))
                .toList();
    }

    private static Row row(ResultSet rs) throws SQLException {
        return new Row(
                rs.getObject("id", UUID.class),
                rs.getString("name"),
                rs.getBoolean("administers_system"),
                rs.getString("portal_url"));
    }

    private static @Nullable String portalUrlOf(DepartmentDraft draft) {
        PortalUrl portalUrl = draft.portalUrl();
        return portalUrl == null ? null : portalUrl.value();
    }

    private static ConflictException nameTaken(DepartmentDraft draft) {
        return new ConflictException("department name " + draft.name() + " is already used");
    }
}
