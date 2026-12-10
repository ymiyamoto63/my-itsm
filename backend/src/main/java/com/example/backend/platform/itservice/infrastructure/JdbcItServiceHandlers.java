package com.example.backend.platform.itservice.infrastructure;

import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcItServiceHandlers implements ItServiceHandlers {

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

    JdbcItServiceHandlers(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<ItServiceKey> closedTo(UserId agent) {
        return Set.copyOf(jdbc.sql("SELECT d.key FROM services d WHERE NOT " + HANDLED)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new ItServiceKey(rs.getString("key")))
                .list());
    }

    @Override
    public Set<ItServiceId> handledBy(UserId agent) {
        return Set.copyOf(jdbc.sql("SELECT d.id FROM services d WHERE " + HANDLED)
                .param("agent", agent.value())
                .query((rs, rowNum) -> new ItServiceId(rs.getObject("id", UUID.class)))
                .list());
    }

    @Override
    public boolean leadsDepartmentOf(UserId staff, ItServiceKey itService) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM services d WHERE d.key = :key AND " + LED + ")")
                .param("agent", staff.value())
                .param("key", itService.value())
                .param("lead", DepartmentRole.LEAD.name())
                .query(Boolean.class)
                .single();
    }

    @Override
    public boolean approvesFor(UserId staff, ItServiceKey itService) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM services d WHERE d.key = :key AND " + APPROVES + ")")
                .param("agent", staff.value())
                .param("key", itService.value())
                .param("roles", new String[] {DepartmentRole.LEAD.name(), DepartmentRole.REGULAR.name()})
                .query(Boolean.class)
                .single();
    }

    @Override
    public List<UserId> approversOf(ItServiceKey itService) {
        return jdbc.sql("""
                        SELECT m.user_id FROM services d
                        JOIN department_members m ON m.department_id = d.department_id
                        WHERE d.key = :key AND m.role = ANY(:roles)
                        ORDER BY m.user_id
                        """)
                .param("key", itService.value())
                .param("roles", new String[] {DepartmentRole.LEAD.name(), DepartmentRole.REGULAR.name()})
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .list();
    }

    @Override
    public Set<ItServiceKey> approvedBy(UserId staff) {
        return Set.copyOf(jdbc.sql("SELECT d.key FROM services d WHERE " + APPROVES)
                .param("agent", staff.value())
                .param("roles", new String[] {DepartmentRole.LEAD.name(), DepartmentRole.REGULAR.name()})
                .query((rs, rowNum) -> new ItServiceKey(rs.getString("key")))
                .list());
    }

    @Override
    public boolean repliesNeedApproval(ItServiceKey itService) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM services WHERE key = :key AND replies_need_approval)")
                .param("key", itService.value())
                .query(Boolean.class)
                .single();
    }
}
