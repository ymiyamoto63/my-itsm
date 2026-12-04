package com.example.backend.platform.project.infrastructure;

import com.example.backend.platform.project.application.ServiceProjects;
import com.example.backend.platform.project.domain.PortalColor;
import com.example.backend.platform.project.domain.PortalLook;
import com.example.backend.platform.project.domain.ProjectDetails;
import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.domain.ConflictException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcServiceProjects implements ServiceProjects {

    private static final String COLUMNS = "id, key, name, description, portal_greeting, portal_color";

    private final JdbcClient jdbc;

    JdbcServiceProjects(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ServiceProject> findAll() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM service_projects ORDER BY name, key")
                .query(JdbcServiceProjects::map)
                .list();
    }

    @Override
    public Optional<ServiceProject> findByKey(ProjectKey key) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM service_projects WHERE key = :key")
                .param("key", key.value())
                .query(JdbcServiceProjects::map)
                .optional();
    }

    @Override
    public ServiceProject insert(ProjectKey key, ProjectDetails details) {
        try {
            return jdbc.sql("""
                            INSERT INTO service_projects (key, name, description)
                            VALUES (:key, :name, :description)
                            RETURNING\s""" + COLUMNS)
                    .param("key", key.value())
                    .param("name", details.name())
                    .param("description", details.description())
                    .query(JdbcServiceProjects::map)
                    .single();
        } catch (DuplicateKeyException e) {
            throw new ConflictException("project key " + key.value() + " is already used");
        }
    }

    @Override
    public void update(ServiceProject project) {
        jdbc.sql("""
                        UPDATE service_projects
                        SET name = :name, description = :description, portal_greeting = :greeting, portal_color = :color
                        WHERE id = :id
                        """)
                .param("name", project.details().name())
                .param("description", project.details().description())
                .param("greeting", project.portal().greeting())
                .param("color", project.portal().color().name())
                .param("id", project.id().value())
                .update();
    }

    private static ServiceProject map(ResultSet rs, int rowNum) throws SQLException {
        return new ServiceProject(
                new ProjectId(rs.getObject("id", UUID.class)),
                new ProjectKey(rs.getString("key")),
                new ProjectDetails(rs.getString("name"), rs.getString("description")),
                new PortalLook(rs.getString("portal_greeting"), PortalColor.valueOf(rs.getString("portal_color"))));
    }
}
