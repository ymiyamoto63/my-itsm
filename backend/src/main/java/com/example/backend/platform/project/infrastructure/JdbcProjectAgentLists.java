package com.example.backend.platform.project.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.application.ProjectAgentLists;
import com.example.backend.platform.project.domain.AgentAccess;
import com.example.backend.platform.project.domain.ProjectAgents;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcProjectAgentLists implements ProjectAgentLists {

    private final JdbcClient jdbc;

    JdbcProjectAgentLists(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ProjectAgents find(ProjectId project) {
        AgentAccess access = jdbc.sql("SELECT agent_access FROM service_projects WHERE id = :project")
                .param("project", project.value())
                .query((rs, rowNum) -> AgentAccess.valueOf(rs.getString("agent_access")))
                .single();
        Set<UserId> agents = new HashSet<>(jdbc.sql("SELECT user_id FROM project_agents WHERE project_id = :project")
                .param("project", project.value())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list());
        return new ProjectAgents(access, agents);
    }

    @Override
    public void save(ProjectId project, ProjectAgents agents) {
        jdbc.sql("UPDATE service_projects SET agent_access = :access WHERE id = :project")
                .param("access", agents.access().name())
                .param("project", project.value())
                .update();
        jdbc.sql("DELETE FROM project_agents WHERE project_id = :project")
                .param("project", project.value())
                .update();
        for (UserId agent : agents.agents()) {
            jdbc.sql("INSERT INTO project_agents (project_id, user_id) VALUES (:project, :agent)")
                    .param("project", project.value())
                    .param("agent", agent.value())
                    .update();
        }
    }

    @Override
    public Set<ProjectKey> closedTo(UserId agent) {
        return Set.copyOf(jdbc.sql("""
                        SELECT p.key FROM service_projects p
                        WHERE p.agent_access = 'LISTED'
                          AND NOT EXISTS (SELECT 1 FROM project_agents a WHERE a.project_id = p.id AND a.user_id = :agent)
                        """)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new ProjectKey(rs.getString("key")))
                .list());
    }
}
