package com.example.backend.organization.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record OrganizationChanged(User actor, String organization, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        CREATED,
        RENAMED,
        DELETED,
        MEMBER_ADDED,
        MEMBER_REMOVED
    }
}
