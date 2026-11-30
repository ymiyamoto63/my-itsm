package com.example.backend.worklog.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;

public record WorkLog(WorkLogId id, Participant author, WorkLogDraft draft) {

    public boolean canBeChangedBy(User user) {
        return user.role() == Role.ADMIN || author.id().equals(user.id());
    }
}
