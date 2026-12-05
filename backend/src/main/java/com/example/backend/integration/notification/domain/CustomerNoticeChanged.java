package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record CustomerNoticeChanged(
        User actor, ItServiceKey itService, CustomerEvent event, boolean reset, List<SettingChange> changes) {}
