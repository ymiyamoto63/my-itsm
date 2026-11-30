package com.example.backend.servicecatalog.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record ItServiceChanged(User actor, String service, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        CREATED,
        CHANGED,
        DELETED
    }
}
