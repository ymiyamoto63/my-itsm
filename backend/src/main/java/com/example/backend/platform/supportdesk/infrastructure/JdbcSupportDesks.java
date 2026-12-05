package com.example.backend.platform.supportdesk.infrastructure;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.PortalColor;
import com.example.backend.platform.supportdesk.domain.PortalLook;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskDetails;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSupportDesks implements SupportDesks {

    private static final String COLUMNS = "id, key, name, description, department_id, portal_greeting, portal_color";

    private final JdbcClient jdbc;

    JdbcSupportDesks(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SupportDesk> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM support_desks ORDER BY name, key")
                .query(JdbcSupportDesks::map)
                .list();
    }

    @Override
    public Optional<SupportDesk> findByKey(SupportDeskKey key) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM support_desks WHERE key = :key")
                .param("key", key.value())
                .query(JdbcSupportDesks::map)
                .optional();
    }

    @Override
    public SupportDesk insert(SupportDeskKey key, SupportDeskDetails details) {
        try {
            return jdbc.sql("""
                            INSERT INTO support_desks (key, name, description, department_id)
                            VALUES (:key, :name, :description, :department)
                            RETURNING\s""" + COLUMNS)
                    .param("key", key.value())
                    .param("name", details.name())
                    .param("description", details.description())
                    .param("department", details.department().value())
                    .query(JdbcSupportDesks::map)
                    .single();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("supportDesk key " + key.value() + " is already used");
        }
    }

    @Override
    public void update(SupportDesk supportDesk) {
        jdbc.sql("""
                        UPDATE support_desks
                        SET name = :name, description = :description, department_id = :department,
                            portal_greeting = :greeting, portal_color = :color
                        WHERE id = :id
                        """)
                .param("name", supportDesk.details().name())
                .param("description", supportDesk.details().description())
                .param("department", supportDesk.details().department().value())
                .param("greeting", supportDesk.portal().greeting())
                .param("color", supportDesk.portal().color().name())
                .param("id", supportDesk.id().value())
                .update();
    }

    @Override
    public Set<SupportDeskId> openToEveryone() {
        return Set.copyOf(jdbc.sql("""
                        SELECT s.id FROM support_desks s
                        JOIN departments d ON d.id = s.department_id
                        WHERE d.administers_system
                        """)
                .query((rs, rowNum) -> new SupportDeskId(rs.getObject("id", UUID.class)))
                .list());
    }

    private static SupportDesk map(ResultSet rs, int rowNum) throws SQLException {
        return new SupportDesk(
                new SupportDeskId(rs.getObject("id", UUID.class)),
                new SupportDeskKey(rs.getString("key")),
                new SupportDeskDetails(
                        rs.getString("name"),
                        rs.getString("description"),
                        new DepartmentId(rs.getObject("department_id", UUID.class))),
                new PortalLook(rs.getString("portal_greeting"), PortalColor.valueOf(rs.getString("portal_color"))));
    }
}
