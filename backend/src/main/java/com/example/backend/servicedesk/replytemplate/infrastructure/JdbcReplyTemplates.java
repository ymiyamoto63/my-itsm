package com.example.backend.servicedesk.replytemplate.infrastructure;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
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
    public List<ReplyTemplate> findBySupportDesk(SupportDeskId supportDesk) {
        return jdbc.sql(
                        "SELECT id, name, body FROM reply_templates WHERE support_desk_id = :supportDesk ORDER BY name, id")
                .param("supportDesk", supportDesk.value())
                .query(JdbcReplyTemplates::map)
                .list();
    }

    @Override
    public int countBySupportDesk(SupportDeskId supportDesk) {
        return jdbc.sql("SELECT count(*) FROM reply_templates WHERE support_desk_id = :supportDesk")
                .param("supportDesk", supportDesk.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public ReplyTemplate insert(SupportDeskId supportDesk, ReplyTemplateDraft draft) {
        try {
            return jdbc.sql("""
                            INSERT INTO reply_templates (support_desk_id, name, body)
                            VALUES (:supportDesk, :name, :body)
                            RETURNING id, name, body
                            """)
                    .param("supportDesk", supportDesk.value())
                    .param("name", draft.name())
                    .param("body", draft.body())
                    .query(JdbcReplyTemplates::map)
                    .single();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
    }

    @Override
    public Optional<ReplyTemplate> update(SupportDeskId supportDesk, ReplyTemplateId id, ReplyTemplateDraft draft) {
        try {
            return jdbc.sql("""
                            UPDATE reply_templates SET name = :name, body = :body
                            WHERE id = :id AND support_desk_id = :supportDesk
                            RETURNING id, name, body
                            """)
                    .param("id", id.value())
                    .param("supportDesk", supportDesk.value())
                    .param("name", draft.name())
                    .param("body", draft.body())
                    .query(JdbcReplyTemplates::map)
                    .optional();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
    }

    @Override
    public boolean delete(SupportDeskId supportDesk, ReplyTemplateId id) {
        return jdbc.sql("DELETE FROM reply_templates WHERE id = :id AND support_desk_id = :supportDesk")
                        .param("id", id.value())
                        .param("supportDesk", supportDesk.value())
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
