package com.example.backend.servicedesk.replytemplate.domain;

import com.example.backend.shared.domain.Text;

public record ReplyTemplateDraft(String name, String body) {

    public static final int NAME_LIMIT = 100;
    public static final int BODY_LIMIT = 10_000;

    public ReplyTemplateDraft {
        name = Text.required(name, "template name", NAME_LIMIT);
        body = Text.required(body, "template body", BODY_LIMIT);
    }
}
