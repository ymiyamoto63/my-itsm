package com.example.backend.team.infrastructure;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.team.application.Teams;
import com.example.backend.team.domain.AssignmentMethod;
import com.example.backend.team.domain.HandledRequestType;
import com.example.backend.team.domain.Rotation;
import com.example.backend.team.domain.Team;
import com.example.backend.team.domain.TeamDraft;
import com.example.backend.team.domain.TeamId;
import com.example.backend.team.domain.TeamRef;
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

    private record Row(TeamId id, ProjectKey project, String name, AssignmentMethod assignment) {}

    private record Lock(
            AssignmentMethod assignment, @Nullable UserId lastAssigned) {}

    private final JdbcClient jdbc;

    JdbcTeams(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Team> findByProject(ProjectId project) {
        return withMembers(jdbc.sql("""
                        SELECT t.id, p.key, t.name, t.assignment FROM teams t JOIN service_projects p ON p.id = t.project_id
                        WHERE t.project_id = :project ORDER BY t.name, t.id
                        """)
                .param("project", project.value())
                .query(JdbcTeams::row)
                .list());
    }

    @Override
    public Optional<Team> findById(TeamId id) {
        return withMembers(jdbc.sql("""
                                SELECT t.id, p.key, t.name, t.assignment FROM teams t JOIN service_projects p ON p.id = t.project_id
                                WHERE t.id = :id
                                """)
                        .param("id", id.value())
                        .query(JdbcTeams::row)
                        .list())
                .stream()
                .findFirst();
    }

    @Override
    public int countByProject(ProjectId project) {
        return jdbc.sql("SELECT count(*) FROM teams WHERE project_id = :project")
                .param("project", project.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public Team insert(ProjectId project, TeamDraft draft) {
        UUID id;
        try {
            id = jdbc.sql(
                            "INSERT INTO teams (project_id, name, assignment) VALUES (:project, :name, :assignment) RETURNING id")
                    .param("project", project.value())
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
                .map(lock -> new Rotation(lock.assignment(), assignable(id), lock.lastAssigned()));
    }

    private List<Participant> assignable(TeamId id) {
        return jdbc.sql("""
                        SELECT u.id, u.display_name
                        FROM team_members m JOIN users u ON u.id = m.user_id
                        WHERE m.team_id = :team AND u.role IN ('AGENT', 'ADMIN') AND u.deactivated_at IS NULL
                        ORDER BY u.display_name, u.id
                        """)
                .param("team", id.value())
                .query(JdbcTeams::participant)
                .list();
    }

    @Override
    public void recordAssignment(TeamId id, UserId assignee) {
        jdbc.sql("UPDATE teams SET last_assigned_id = :assignee WHERE id = :id")
                .param("id", id.value())
                .param("assignee", assignee.value())
                .update();
    }

    private static @Nullable UserId lastAssigned(@Nullable UUID id) {
        return id == null ? null : new UserId(id);
    }

    private static Participant participant(ResultSet rs, int rowNum) throws SQLException {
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
                        FROM request_types type JOIN teams team ON team.project_id = type.project_id
                        WHERE team.id = :team AND type.id = ANY(:types)
                        """).param("team", id.value()).param("types", types).update();
        if (handled != types.length) {
            throw new InvalidInputException("a team handles only request types of its own project");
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
        Map<UUID, List<Participant>> members = jdbc
                .sql("""
                        SELECT m.team_id, u.id, u.display_name
                        FROM team_members m JOIN users u ON u.id = m.user_id
                        WHERE m.team_id = ANY(:teams)
                        ORDER BY u.display_name, u.id
                        """)
                .param("teams", ids)
                .query((rs, row) -> Map.entry(rs.getObject("team_id", UUID.class), participant(rs, row)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return rows.stream()
                .map(row -> new Team(
                        row.id(),
                        row.project(),
                        row.name(),
                        members.getOrDefault(row.id().value(), List.of()),
                        row.assignment(),
                        handled.getOrDefault(row.id().value(), List.of())))
                .toList();
    }

    private static Row row(ResultSet rs, int rowNum) throws SQLException {
        return new Row(
                new TeamId(rs.getObject("id", UUID.class)),
                new ProjectKey(rs.getString("key")),
                rs.getString("name"),
                AssignmentMethod.valueOf(rs.getString("assignment")));
    }

    private static ConflictException duplicateName(TeamDraft draft) {
        return new ConflictException("a team named " + draft.name() + " already exists");
    }
}
