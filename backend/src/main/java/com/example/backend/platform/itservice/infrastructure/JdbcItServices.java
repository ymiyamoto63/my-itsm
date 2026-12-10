package com.example.backend.platform.itservice.infrastructure;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceDetails;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.PortalColor;
import com.example.backend.platform.itservice.domain.PortalIcon;
import com.example.backend.platform.itservice.domain.PortalLook;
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
class JdbcItServices implements ItServices {

    private static final String COLUMNS =
            "id, key, name, description, department_id, replies_need_approval, portal_greeting, portal_color, portal_icon";

    private final JdbcClient jdbc;

    JdbcItServices(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ItService> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM services ORDER BY name, key")
                .query(JdbcItServices::map)
                .list();
    }

    @Override
    public Optional<ItService> findByKey(ItServiceKey key) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM services WHERE key = :key")
                .param("key", key.value())
                .query(JdbcItServices::map)
                .optional();
    }

    @Override
    public ItService insert(ItServiceKey key, ItServiceDetails details) {
        try {
            return jdbc.sql("""
                            INSERT INTO services (key, name, description, department_id, replies_need_approval)
                            VALUES (:key, :name, :description, :department, :repliesNeedApproval)
                            RETURNING\s""" + COLUMNS)
                    .param("key", key.value())
                    .param("name", details.name())
                    .param("description", details.description())
                    .param("department", details.department().value())
                    .param("repliesNeedApproval", details.repliesNeedApproval())
                    .query(JdbcItServices::map)
                    .single();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("itService key " + key.value() + " is already used");
        }
    }

    @Override
    public void update(ItService itService) {
        jdbc.sql("""
                        UPDATE services
                        SET name = :name, description = :description, department_id = :department,
                            replies_need_approval = :repliesNeedApproval,
                            portal_greeting = :greeting, portal_color = :color, portal_icon = :icon
                        WHERE id = :id
                        """)
                .param("name", itService.details().name())
                .param("description", itService.details().description())
                .param("department", itService.details().department().value())
                .param("repliesNeedApproval", itService.details().repliesNeedApproval())
                .param("greeting", itService.portal().greeting())
                .param("color", itService.portal().color().name())
                .param("icon", itService.portal().icon().name())
                .param("id", itService.id().value())
                .update();
    }

    @Override
    public Set<ItServiceId> openToEveryone() {
        return Set.copyOf(jdbc.sql("""
                        SELECT s.id FROM services s
                        JOIN departments d ON d.id = s.department_id
                        WHERE d.administers_system
                        """)
                .query((rs, rowNum) -> new ItServiceId(rs.getObject("id", UUID.class)))
                .list());
    }

    private static ItService map(ResultSet rs, int rowNum) throws SQLException {
        return new ItService(
                new ItServiceId(rs.getObject("id", UUID.class)),
                new ItServiceKey(rs.getString("key")),
                new ItServiceDetails(
                        rs.getString("name"),
                        rs.getString("description"),
                        new DepartmentId(rs.getObject("department_id", UUID.class)),
                        rs.getBoolean("replies_need_approval")),
                new PortalLook(
                        rs.getString("portal_greeting"),
                        PortalColor.valueOf(rs.getString("portal_color")),
                        PortalIcon.valueOf(rs.getString("portal_icon"))));
    }
}
