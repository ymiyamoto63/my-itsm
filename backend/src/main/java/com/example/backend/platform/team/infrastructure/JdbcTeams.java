package com.example.backend.platform.team.infrastructure;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.team.application.Teams;
import com.example.backend.platform.team.domain.AssignmentMethod;
import com.example.backend.platform.team.domain.Rotation;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamDraft;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTeams implements Teams {

    private record Row(
            TeamId id,
            DepartmentId department,
            String name,
            AssignmentMethod assignment,
            @Nullable EmailAddress digestAddress) {}

    private record Lock(
            AssignmentMethod assignment, @Nullable UserId lastAssigned) {}

    private final JdbcClient jdbc;

    JdbcTeams(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Team> findByDepartment(DepartmentId department) {
        return withMembers(jdbc.sql("""
                        SELECT t.id, t.department_id, t.name, t.assignment, t.digest_address FROM teams t
                        WHERE t.department_id = :department ORDER BY t.name, t.id
                        """)
                .param("department", department.value())
                .query(JdbcTeams::row)
                .list());
    }

    @Override
    public Optional<Team> findById(TeamId id) {
        return withMembers(jdbc.sql("""
                                SELECT t.id, t.department_id, t.name, t.assignment, t.digest_address FROM teams t
                                WHERE t.id = :id
                                """)
                        .param("id", id.value())
                        .query(JdbcTeams::row)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public List<Team> findByMember(UserId member) {
        return withMembers(jdbc.sql("""
                        SELECT t.id, t.department_id, t.name, t.assignment, t.digest_address FROM teams t
                        WHERE EXISTS (SELECT 1 FROM team_members m WHERE m.team_id = t.id AND m.user_id = :member)
                        ORDER BY t.name, t.id
                        """)
                .param("member", member.value())
                .query(JdbcTeams::row)
                .list());
    }

    @Override
    public List<Team> findWithDigestAddress() {
        return withMembers(jdbc.sql("""
                        SELECT t.id, t.department_id, t.name, t.assignment, t.digest_address FROM teams t
                        WHERE t.digest_address IS NOT NULL ORDER BY t.name, t.id
                        """).query(JdbcTeams::row).list());
    }

    @Override
    public int countByDepartment(DepartmentId department) {
        return jdbc.sql("SELECT count(*) FROM teams WHERE department_id = :department")
                .param("department", department.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public Team insert(DepartmentId department, TeamDraft draft) {
        UUID id;
        try {
            id = jdbc.sql("""
                            INSERT INTO teams (department_id, name, assignment, digest_address)
                            VALUES (:department, :name, :assignment, :digestAddress) RETURNING id
                            """)
                    .param("department", department.value())
                    .param("digestAddress", address(draft))
                    .param("name", draft.name())
                    .param("assignment", draft.assignment().name())
                    .query(UUID.class)
                    .single();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
        replaceMembers(new TeamId(id), draft);
        return findById(new TeamId(id)).orElseThrow();
    }

    @Override
    public Team update(TeamId id, TeamDraft draft) {
        try {
            jdbc.sql("""
                            UPDATE teams SET name = :name, assignment = :assignment, digest_address = :digestAddress
                            WHERE id = :id
                            """)
                    .param("id", id.value())
                    .param("digestAddress", address(draft))
                    .param("name", draft.name())
                    .param("assignment", draft.assignment().name())
                    .update();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
        replaceMembers(id, draft);
        return findById(id).orElseThrow();
    }

    @Override
    public void delete(TeamId id) {
        jdbc.sql("DELETE FROM teams WHERE id = :id").param("id", id.value()).update();
    }

    @Override
    public Optional<Rotation> lockRotation(TeamId id) {
        return jdbc.sql("SELECT assignment, last_assigned_id FROM teams WHERE id = :id FOR UPDATE")
                .param("id", id.value())
                .query((rs, rowNum) -> new Lock(
                        AssignmentMethod.valueOf(rs.getString("assignment")),
                        lastAssigned(rs.getObject("last_assigned_id", UUID.class))))
                .optional()
                .map(lock -> new Rotation(
                        lock.assignment(),
                        activeStaff(new UUID[] {id.value()}).getOrDefault(id.value(), List.of()),
                        lock.lastAssigned()));
    }

    private Map<UUID, List<Participant>> activeStaff(UUID[] teams) {
        return jdbc
                .sql("""
                        SELECT m.team_id, u.id, u.display_name
                        FROM team_members m JOIN users u ON u.id = m.user_id
                        WHERE m.team_id = ANY(:teams) AND u.role = 'AGENT' AND u.deactivated_at IS NULL
                        ORDER BY u.display_name, u.id
                        """)
                .param("teams", teams)
                .query((rs, row) -> Map.entry(rs.getObject("team_id", UUID.class), participant(rs)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    @Override
    public void recordAssignment(TeamId id, UserId assignee) {
        jdbc.sql("UPDATE teams SET last_assigned_id = :assignee WHERE id = :id")
                .param("id", id.value())
                .param("assignee", assignee.value())
                .update();
    }

    @Override
    public void removeMembersOutsideDepartments() {
        jdbc.sql("""
                        DELETE FROM team_members m
                        USING teams t
                        WHERE t.id = m.team_id
                          AND NOT EXISTS (
                              SELECT 1 FROM department_members dm
                              WHERE dm.department_id = t.department_id AND dm.user_id = m.user_id)
                        """).update();
    }

    private static @Nullable UserId lastAssigned(@Nullable UUID id) {
        return id == null ? null : new UserId(id);
    }

    private static Participant participant(ResultSet rs) throws SQLException {
        return new Participant(new UserId(rs.getObject("id", UUID.class)), rs.getString("display_name"));
    }

    private void replaceMembers(TeamId id, TeamDraft draft) {
        jdbc.sql("DELETE FROM team_members WHERE team_id = :team")
                .param("team", id.value())
                .update();
        jdbc.sql("INSERT INTO team_members (team_id, user_id) SELECT :team, unnest(:users)")
                .param("team", id.value())
                .param("users", draft.members().stream().map(UserId::value).toArray(UUID[]::new))
                .update();
    }

    private List<Team> withMembers(List<Row> rows) {
        UUID[] ids = rows.stream().map(row -> row.id().value()).toArray(UUID[]::new);
        Map<UUID, List<Participant>> members = activeStaff(ids);
        return rows.stream()
                .map(row -> new Team(
                        row.id(),
                        row.department(),
                        row.name(),
                        members.getOrDefault(row.id().value(), List.of()),
                        row.assignment(),
                        row.digestAddress()))
                .toList();
    }

    private static Row row(ResultSet rs, int rowNum) throws SQLException {
        return new Row(
                new TeamId(rs.getObject("id", UUID.class)),
                new DepartmentId(rs.getObject("department_id", UUID.class)),
                rs.getString("name"),
                AssignmentMethod.valueOf(rs.getString("assignment")),
                digestAddress(rs.getString("digest_address")));
    }

    private static @Nullable EmailAddress digestAddress(@Nullable String value) {
        return value == null ? null : new EmailAddress(value);
    }

    private static @Nullable String address(TeamDraft draft) {
        EmailAddress address = draft.digestAddress();
        return address == null ? null : address.value();
    }

    private static ConflictException duplicateName(TeamDraft draft) {
        return new ConflictException("a team named " + draft.name() + " already exists");
    }
}
