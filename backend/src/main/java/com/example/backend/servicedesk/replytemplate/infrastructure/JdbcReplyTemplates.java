package com.example.backend.servicedesk.replytemplate.infrastructure;

import com.example.backend.platform.project.domain.ProjectId;
import com.example.backend.servicedesk.replytemplate.application.ReplyTemplates;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplate;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateDraft;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateId;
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
class JdbcReplyTemplates implements ReplyTemplates {

    private final JdbcClient jdbc;

    JdbcReplyTemplates(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ReplyTemplate> findByProject(ProjectId project) {
        return jdbc.sql("SELECT id, name, body FROM reply_templates WHERE project_id = :project ORDER BY name, id")
                .param("project", project.value())
                .query(JdbcReplyTemplates::map)
                .list();
    }

    @Override
    public int countByProject(ProjectId project) {
        return jdbc.sql("SELECT count(*) FROM reply_templates WHERE project_id = :project")
                .param("project", project.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public ReplyTemplate insert(ProjectId project, ReplyTemplateDraft draft) {
        try {
            return jdbc.sql("""
                            INSERT INTO reply_templates (project_id, name, body)
                            VALUES (:project, :name, :body)
                            RETURNING id, name, body
                            """)
                    .param("project", project.value())
                    .param("name", draft.name())
                    .param("body", draft.body())
                    .query(JdbcReplyTemplates::map)
                    .single();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
    }

    @Override
    public Optional<ReplyTemplate> update(ProjectId project, ReplyTemplateId id, ReplyTemplateDraft draft) {
        try {
            return jdbc.sql("""
                            UPDATE reply_templates SET name = :name, body = :body
                            WHERE id = :id AND project_id = :project
                            RETURNING id, name, body
                            """)
                    .param("id", id.value())
                    .param("project", project.value())
                    .param("name", draft.name())
                    .param("body", draft.body())
                    .query(JdbcReplyTemplates::map)
                    .optional();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
    }

    @Override
    public boolean delete(ProjectId project, ReplyTemplateId id) {
        return jdbc.sql("DELETE FROM reply_templates WHERE id = :id AND project_id = :project")
                        .param("id", id.value())
                        .param("project", project.value())
                        .update()
                > 0;
    }

    private static ConflictException duplicateName(ReplyTemplateDraft draft) {
        return new ConflictException("a reply template named " + draft.name() + " already exists");
    }

    private static ReplyTemplate map(ResultSet rs, int rowNum) throws SQLException {
        return new ReplyTemplate(
                new ReplyTemplateId(rs.getObject("id", UUID.class)),
                new ReplyTemplateDraft(rs.getString("name"), rs.getString("body")));
    }
}
