package com.example.backend.notification.domain;

import com.example.backend.identity.domain.User;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record CustomerNoticeChanged(
        User actor, ProjectKey project, CustomerEvent event, boolean reset, List<SettingChange> changes) {}
