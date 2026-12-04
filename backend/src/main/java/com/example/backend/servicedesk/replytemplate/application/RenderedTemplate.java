package com.example.backend.servicedesk.replytemplate.application;

import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateId;

public record RenderedTemplate(ReplyTemplateId id, String name, String body) {}
