package com.example.backend.platform.supportdesk.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record SupportDeskSettingChanged(
        User actor,
        SupportDeskKey supportDesk,
        SupportDeskSetting setting,
        @Nullable String requestType,
        List<SettingChange> changes) {}
