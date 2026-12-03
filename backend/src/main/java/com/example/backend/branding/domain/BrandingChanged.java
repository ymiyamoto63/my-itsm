package com.example.backend.branding.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record BrandingChanged(User actor, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        RENAMED,
        LOGO_CHANGED,
        LOGO_REMOVED
    }
}
