package com.example.backend.task.domain;

import com.example.backend.shared.domain.Text;
import com.example.backend.team.domain.TeamId;
import org.jspecify.annotations.Nullable;

public record TaskTemplate(String title, @Nullable TeamId team) {

    public TaskTemplate {
        title = Text.required(title, "task title", TaskDraft.TITLE_LIMIT);
    }

    public TaskDraft draft() {
        return new TaskDraft(title, team, null);
    }
}
