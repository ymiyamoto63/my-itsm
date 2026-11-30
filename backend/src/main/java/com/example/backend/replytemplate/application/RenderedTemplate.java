package com.example.backend.replytemplate.application;

import com.example.backend.replytemplate.domain.ReplyTemplateId;

public record RenderedTemplate(ReplyTemplateId id, String name, String body) {}
