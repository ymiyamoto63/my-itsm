package com.example.backend.replytemplate.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.replytemplate.domain.ReplyTemplate;
import com.example.backend.replytemplate.domain.ReplyTemplateDraft;
import com.example.backend.replytemplate.domain.ReplyTemplateId;
import java.util.List;
import java.util.Optional;

public interface ReplyTemplates {

    List<ReplyTemplate> findByProject(ProjectId project);

    int countByProject(ProjectId project);

    ReplyTemplate insert(ProjectId project, ReplyTemplateDraft draft);

    Optional<ReplyTemplate> update(ProjectId project, ReplyTemplateId id, ReplyTemplateDraft draft);

    boolean delete(ProjectId project, ReplyTemplateId id);
}
