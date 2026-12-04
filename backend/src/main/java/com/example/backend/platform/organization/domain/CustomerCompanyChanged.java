package com.example.backend.platform.organization.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record CustomerCompanyChanged(User actor, String company, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        CREATED,
        RENAMED,
        DELETED
    }
}
