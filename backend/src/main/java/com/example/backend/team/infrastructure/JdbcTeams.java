package com.example.backend.team.infrastructure;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.team.application.Teams;
import com.example.backend.team.domain.Team;
import com.example.backend.team.domain.TeamDraft;
import com.example.backend.team.domain.TeamId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcTeams implements Teams {

    private record Row(TeamId id, ProjectKey project, String name) {}

    private final JdbcClient jdbc;

    JdbcTeams(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Team> findByProject(ProjectId project) {
        return withMembers(jdbc.sql("""
                        SELECT t.id, p.key, t.name FROM teams t JOIN service_projects p ON p.id = t.project_id
                        WHERE t.project_id = :project ORDER BY t.name, t.id
                        """)
                .param("project", project.value())
                .query(JdbcTeams::row)
                .list());
    }

    @Override
    public Optional<Team> findById(TeamId id) {
        return withMembers(jdbc.sql("""
                                SELECT t.id, p.key, t.name FROM teams t JOIN service_projects p ON p.id = t.project_id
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
            id = jdbc.sql("INSERT INTO teams (project_id, name) VALUES (:project, :name) RETURNING id")
                    .param("project", project.value())
                    .param("name", draft.name())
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
            jdbc.sql("UPDATE teams SET name = :name WHERE id = :id")
                    .param("id", id.value())
                    .param("name", draft.name())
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
        Map<UUID, List<Participant>> members = jdbc
                .sql("""
                        SELECT m.team_id, u.id, u.display_name
                        FROM team_members m JOIN users u ON u.id = m.user_id
                        WHERE m.team_id = ANY(:teams)
                        ORDER BY u.display_name, u.id
                        """)
                .param("teams", rows.stream().map(row -> row.id().value()).toArray(UUID[]::new))
                .query((rs, row) -> Map.entry(
                        rs.getObject("team_id", UUID.class),
                        new Participant(new UserId(rs.getObject("id", UUID.class)), rs.getString("display_name"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return rows.stream()
                .map(row -> new Team(
                        row.id(),
                        row.project(),
                        row.name(),
                        members.getOrDefault(row.id().value(), List.of())))
                .toList();
    }

    private static Row row(ResultSet rs, int rowNum) throws SQLException {
        return new Row(
                new TeamId(rs.getObject("id", UUID.class)), new ProjectKey(rs.getString("key")), rs.getString("name"));
    }

    private static ConflictException duplicateName(TeamDraft draft) {
        return new ConflictException("a team named " + draft.name() + " already exists");
    }
}
