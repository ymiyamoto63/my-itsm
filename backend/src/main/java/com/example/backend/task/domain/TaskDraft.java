package com.example.backend.task.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.shared.domain.Text;
import com.example.backend.team.domain.TeamId;
import org.jspecify.annotations.Nullable;

public record TaskDraft(
        String title, @Nullable TeamId team, @Nullable UserId assignee) {

    public static final int TITLE_LIMIT = 200;

    public TaskDraft {
        title = Text.required(title, "task title", TITLE_LIMIT);
    }
}
