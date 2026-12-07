package com.example.backend.platform.branding.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record BrandingChanged(User actor, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        RENAMED,
        RECOLORED,
        LOGO_CHANGED,
        LOGO_REMOVED
    }
}
