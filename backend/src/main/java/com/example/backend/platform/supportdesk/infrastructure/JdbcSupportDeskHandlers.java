package com.example.backend.platform.supportdesk.infrastructure;

import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.application.SupportDeskHandlers;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSupportDeskHandlers implements SupportDeskHandlers {

    private static final String HANDLED = """
            EXISTS (SELECT 1 FROM department_members m WHERE m.department_id = d.department_id AND m.user_id = :agent)
            """;

    private static final String LED = """
            EXISTS (SELECT 1 FROM department_members m
                    WHERE m.department_id = d.department_id AND m.user_id = :agent AND m.role = :lead)
            """;

    private static final String APPROVES = """
            EXISTS (SELECT 1 FROM department_members m
                    WHERE m.department_id = d.department_id AND m.user_id = :agent AND m.role = ANY(:roles))
            """;

    private final JdbcClient jdbc;

    JdbcSupportDeskHandlers(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<SupportDeskKey> closedTo(UserId agent) {
        return Set.copyOf(jdbc.sql("SELECT d.key FROM support_desks d WHERE NOT " + HANDLED)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new SupportDeskKey(rs.getString("key")))
                .list());
    }

    @Override
    public Set<SupportDeskId> handledBy(UserId agent) {
        return Set.copyOf(jdbc.sql("SELECT d.id FROM support_desks d WHERE " + HANDLED)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new SupportDeskId(rs.getObject("id", UUID.class)))
                .list());
    }

    @Override
    public boolean belongsToDepartmentOf(UserId staff, SupportDeskKey supportDesk) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM support_desks d WHERE d.key = :key AND " + HANDLED + ")")
                .param("agent", staff.value())
                .param("key", supportDesk.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public boolean leadsDepartmentOf(UserId staff, SupportDeskKey supportDesk) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM support_desks d WHERE d.key = :key AND " + LED + ")")
                .param("agent", staff.value())
                .param("key", supportDesk.value())
                .param("lead", DepartmentRole.LEAD.name())
                .query(Boolean.class)
                .single();
    }

    @Override
    public boolean approvesFor(UserId staff, SupportDeskKey supportDesk) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM support_desks d WHERE d.key = :key AND " + APPROVES + ")")
                .param("agent", staff.value())
                .param("key", supportDesk.value())
                .param("roles", new String[] {DepartmentRole.LEAD.name(), DepartmentRole.REGULAR.name()})
                .query(Boolean.class)
                .single();
    }
}
