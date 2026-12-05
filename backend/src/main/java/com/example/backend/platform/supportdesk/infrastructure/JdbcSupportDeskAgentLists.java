package com.example.backend.platform.supportdesk.infrastructure;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.application.SupportDeskAgentLists;
import com.example.backend.platform.supportdesk.domain.AgentAccess;
import com.example.backend.platform.supportdesk.domain.SupportDeskAgents;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSupportDeskAgentLists implements SupportDeskAgentLists {

    private final JdbcClient jdbc;

    JdbcSupportDeskAgentLists(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SupportDeskAgents find(SupportDeskId supportDesk) {
        AgentAccess access = jdbc.sql("SELECT agent_access FROM support_desks WHERE id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .query((rs, rowNum) -> AgentAccess.valueOf(rs.getString("agent_access")))
                .single();
        Set<UserId> agents =
                new HashSet<>(jdbc.sql("SELECT user_id FROM support_desk_agents WHERE support_desk_id = :supportDesk")
                        .param("supportDesk", supportDesk.value())
                        .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                        .list());
        return new SupportDeskAgents(access, agents);
    }

    @Override
    public void save(SupportDeskId supportDesk, SupportDeskAgents agents) {
        jdbc.sql("UPDATE support_desks SET agent_access = :access WHERE id = :supportDesk")
                .param("access", agents.access().name())
                .param("supportDesk", supportDesk.value())
                .update();
        jdbc.sql("DELETE FROM support_desk_agents WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .update();
        for (UserId agent : agents.agents()) {
            jdbc.sql("INSERT INTO support_desk_agents (support_desk_id, user_id) VALUES (:supportDesk, :agent)")
                    .param("supportDesk", supportDesk.value())
                    .param("agent", agent.value())
                    .update();
        }
    }

    @Override
    public Set<SupportDeskKey> closedTo(UserId agent) {
        return Set.copyOf(jdbc.sql("""
                        SELECT p.key FROM support_desks p
                        WHERE p.agent_access = 'LISTED'
                          AND NOT EXISTS (SELECT 1 FROM support_desk_agents a WHERE a.support_desk_id = p.id AND a.user_id = :agent)
                        """)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new SupportDeskKey(rs.getString("key")))
                .list());
    }
}
