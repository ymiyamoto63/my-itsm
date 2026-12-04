package com.example.backend.servicedesk.task.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.shared.domain.Text;
import org.jspecify.annotations.Nullable;

public record TaskDraft(
        String title, @Nullable TeamId team, @Nullable UserId assignee) {

    public static final int TITLE_LIMIT = 200;

    public TaskDraft {
        title = Text.required(title, "task title", TITLE_LIMIT);
    }
}
