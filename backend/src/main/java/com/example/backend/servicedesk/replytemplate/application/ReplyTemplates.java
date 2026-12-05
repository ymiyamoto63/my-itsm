package com.example.backend.servicedesk.replytemplate.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplate;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateDraft;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateId;
import java.util.List;
import java.util.Optional;

public interface ReplyTemplates {

    List<ReplyTemplate> findByItService(ItServiceId itService);

    int countByItService(ItServiceId itService);

    ReplyTemplate insert(ItServiceId itService, ReplyTemplateDraft draft);

    Optional<ReplyTemplate> update(ItServiceId itService, ReplyTemplateId id, ReplyTemplateDraft draft);

    boolean delete(ItServiceId itService, ReplyTemplateId id);
}
