package com.example.backend.selfservice.announcement.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record AnnouncementChanged(User actor, String title, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        CREATED,
        CHANGED,
        DELETED,
        NOTIFIED
    }
}
