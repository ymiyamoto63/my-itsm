package com.example.backend.platform.department.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record DepartmentChanged(User actor, String department, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        CREATED,
        CHANGED,
        DELETED,
        DOCUMENT_ADDED,
        DOCUMENT_DELETED,
        CALENDAR_CHANGED,
        TEAM_CREATED,
        TEAM_CHANGED,
        TEAM_DELETED,
        ON_CALL_CHANGED,
        ON_CALL_DELETED,
        ESCALATION_CHANGED
    }
}
