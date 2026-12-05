package com.example.backend.platform.team.infrastructure;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.team.application.Teams;
import com.example.backend.platform.team.domain.AssignmentMethod;
import com.example.backend.platform.team.domain.HandledRequestType;
import com.example.backend.platform.team.domain.Rotation;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamDraft;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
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

    private record Row(TeamId id, SupportDeskKey supportDesk, String name, AssignmentMethod assignment) {}

    private record Lock(
            AssignmentMethod assignment, @Nullable UserId lastAssigned) {}

    private final JdbcClient jdbc;

    JdbcTeams(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Team> findBySupportDesk(SupportDeskId supportDesk) {
        return withMembers(jdbc.sql("""
                        SELECT t.id, p.key, t.name, t.assignment FROM teams t JOIN support_desks p ON p.id = t.support_desk_id
                        WHERE t.support_desk_id = :supportDesk ORDER BY t.name, t.id
                        """)
                .param("supportDesk", supportDesk.value())
                .query(JdbcTeams::row)
                .list());
    }

    @Override
    public Optional<Team> findById(TeamId id) {
        return withMembers(jdbc.sql("""
                                SELECT t.id, p.key, t.name, t.assignment FROM teams t JOIN support_desks p ON p.id = t.support_desk_id
                                WHERE t.id = :id
                                """)
                        .param("id", id.value())
                        .query(JdbcTeams::row)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public int countBySupportDesk(SupportDeskId supportDesk) {
        return jdbc.sql("SELECT count(*) FROM teams WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public Team insert(SupportDeskId supportDesk, TeamDraft draft) {
        UUID id;
        try {
            id = jdbc.sql(
                            "INSERT INTO teams (support_desk_id, name, assignment) VALUES (:supportDesk, :name, :assignment) RETURNING id")
                    .param("supportDesk", supportDesk.value())
                    .param("name", draft.name())
                    .param("assignment", draft.assignment().name())
                    .query(UUID.class)
                    .single();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
        replaceMembers(new TeamId(id), draft);
        replaceRequestTypes(new TeamId(id), draft);
        return findById(new TeamId(id)).orElseThrow();
    }

    @Override
    public Team update(TeamId id, TeamDraft draft) {
        try {
            jdbc.sql("UPDATE teams SET name = :name, assignment = :assignment WHERE id = :id")
                    .param("id", id.value())
                    .param("name", draft.name())
                    .param("assignment", draft.assignment().name())
                    .update();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
        replaceMembers(id, draft);
        replaceRequestTypes(id, draft);
        return findById(id).orElseThrow();
    }

    @Override
    public void delete(TeamId id) {
        jdbc.sql("DELETE FROM teams WHERE id = :id").param("id", id.value()).update();
    }

    @Override
    public Optional<TeamRef> findByRequestType(RequestTypeId type) {
        return jdbc.sql("""
                        SELECT t.id, t.name FROM request_type_teams rt JOIN teams t ON t.id = rt.team_id
                        WHERE rt.request_type_id = :type
                        """)
                .param("type", type.value())
                .query((rs, rowNum) -> new TeamRef(new TeamId(rs.getObject("id", UUID.class)), rs.getString("name")))
                .optional();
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
                        WHERE m.team_id = ANY(:teams) AND u.role IN ('AGENT', 'ADMIN') AND u.deactivated_at IS NULL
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
                        USING teams t, support_desks d
                        WHERE t.id = m.team_id AND d.id = t.support_desk_id
                          AND NOT EXISTS (
                              SELECT 1 FROM department_members dm
                              WHERE dm.department_id = d.department_id AND dm.user_id = m.user_id)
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

    private void replaceRequestTypes(TeamId id, TeamDraft draft) {
        UUID[] types = draft.requestTypes().stream().map(RequestTypeId::value).toArray(UUID[]::new);
        jdbc.sql("DELETE FROM request_type_teams WHERE team_id = :team OR request_type_id = ANY(:types)")
                .param("team", id.value())
                .param("types", types)
                .update();
        int handled =
                jdbc.sql("""
                        INSERT INTO request_type_teams (request_type_id, team_id)
                        SELECT type.id, team.id
                        FROM request_types type JOIN teams team ON team.support_desk_id = type.support_desk_id
                        WHERE team.id = :team AND type.id = ANY(:types)
                        """).param("team", id.value()).param("types", types).update();
        if (handled != types.length) {
            throw new InvalidInputException("a team handles only request types of its own supportDesk");
        }
    }

    private List<Team> withMembers(List<Row> rows) {
        UUID[] ids = rows.stream().map(row -> row.id().value()).toArray(UUID[]::new);
        Map<UUID, List<HandledRequestType>> handled = jdbc
                .sql("""
                        SELECT rt.team_id, type.id, type.name
                        FROM request_type_teams rt JOIN request_types type ON type.id = rt.request_type_id
                        WHERE rt.team_id = ANY(:teams)
                        ORDER BY type.name, type.id
                        """)
                .param("teams", ids)
                .query((rs, row) -> Map.entry(
                        rs.getObject("team_id", UUID.class),
                        new HandledRequestType(
                                new RequestTypeId(rs.getObject("id", UUID.class)), rs.getString("name"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        Map<UUID, List<Participant>> members = activeStaff(ids);
        return rows.stream()
                .map(row -> new Team(
                        row.id(),
                        row.supportDesk(),
                        row.name(),
                        members.getOrDefault(row.id().value(), List.of()),
                        row.assignment(),
                        handled.getOrDefault(row.id().value(), List.of())))
                .toList();
    }

    private static Row row(ResultSet rs, int rowNum) throws SQLException {
        return new Row(
                new TeamId(rs.getObject("id", UUID.class)),
                new SupportDeskKey(rs.getString("key")),
                rs.getString("name"),
                AssignmentMethod.valueOf(rs.getString("assignment")));
    }

    private static ConflictException duplicateName(TeamDraft draft) {
        return new ConflictException("a team named " + draft.name() + " already exists");
    }
}
