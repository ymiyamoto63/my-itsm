package com.example.backend.analytics.worklog.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;

public record WorkLog(WorkLogId id, Participant author, WorkLogDraft draft) {

    public boolean canBeChangedBy(User user) {
        return user.role() == Role.ADMIN || author.id().equals(user.id());
    }
}
