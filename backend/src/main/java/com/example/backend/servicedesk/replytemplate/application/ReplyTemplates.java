package com.example.backend.servicedesk.replytemplate.application;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplate;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateDraft;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateId;
import java.util.List;
import java.util.Optional;

public interface ReplyTemplates {

    List<ReplyTemplate> findBySupportDesk(SupportDeskId supportDesk);

    int countBySupportDesk(SupportDeskId supportDesk);

    ReplyTemplate insert(SupportDeskId supportDesk, ReplyTemplateDraft draft);

    Optional<ReplyTemplate> update(SupportDeskId supportDesk, ReplyTemplateId id, ReplyTemplateDraft draft);

    boolean delete(SupportDeskId supportDesk, ReplyTemplateId id);
}
