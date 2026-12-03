package com.example.backend.serviceaccount.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record ServiceAccountChanged(User actor, String subject, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        CREATED,
        CHANGED,
        DELETED,
        MEMBER_ADDED,
        MEMBER_REMOVED,
        SITES_CHANGED,
        DEPARTMENTS_CHANGED
    }
}
