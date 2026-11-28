package com.example.backend.automation.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.StatusId;
import com.example.backend.shared.domain.Text;
import org.jspecify.annotations.Nullable;

public sealed interface RuleAction {

    record Assign(@Nullable UserId assignee) implements RuleAction {}

    record SetPriority(Priority priority) implements RuleAction {}

    record MoveTo(StatusId status) implements RuleAction {}

    record Comment(String body, boolean internal) implements RuleAction {

        public Comment {
            body = Text.required(body, "comment", 10_000);
        }
    }
}
