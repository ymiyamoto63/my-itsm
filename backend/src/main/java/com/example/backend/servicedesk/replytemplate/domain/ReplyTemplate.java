package com.example.backend.servicedesk.replytemplate.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record ReplyTemplate(ReplyTemplateId id, ReplyTemplateDraft draft) {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(報告者|担当者|自分|依頼番号|件名)}");

    public String renderFor(ServiceRequest request, Participant agent) {
        Map<String, String> values = Map.of(
                "報告者", request.reporter().displayName(),
                "担当者", request.assignee() == null ? "" : request.assignee().displayName(),
                "自分", agent.displayName(),
                "依頼番号", request.key().value(),
                "件名", request.content().summary());
        return PLACEHOLDER
                .matcher(draft.body())
                .replaceAll(match -> Matcher.quoteReplacement(values.getOrDefault(match.group(1), match.group())));
    }
}
