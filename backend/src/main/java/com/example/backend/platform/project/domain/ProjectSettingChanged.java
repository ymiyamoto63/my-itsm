package com.example.backend.platform.project.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record ProjectSettingChanged(
        User actor,
        ProjectKey project,
        ProjectSetting setting,
        @Nullable String requestType,
        List<SettingChange> changes) {}
