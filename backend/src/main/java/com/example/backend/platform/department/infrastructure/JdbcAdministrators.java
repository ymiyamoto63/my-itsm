package com.example.backend.platform.department.infrastructure;

import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.application.Administrators;
import com.example.backend.platform.identity.domain.UserId;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAdministrators implements Administrators {

    private final JdbcClient jdbc;

    JdbcAdministrators(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<UserId> all() {
        return jdbc.sql("""
                        SELECT m.user_id FROM department_members m
                        JOIN departments d ON d.id = m.department_id
                        WHERE d.administers_system AND m.role = :lead
                        """)
                .param("lead", DepartmentRole.LEAD.name())
                .query((rs, rowNum) -> new UserId(rs.getObject("user_id", UUID.class)))
                .set();
    }
}
