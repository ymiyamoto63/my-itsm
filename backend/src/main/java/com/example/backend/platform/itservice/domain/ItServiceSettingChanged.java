package com.example.backend.platform.itservice.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record ItServiceSettingChanged(
        User actor,
        ItServiceKey itService,
        ItServiceSetting setting,
        @Nullable String requestType,
        List<SettingChange> changes) {}
