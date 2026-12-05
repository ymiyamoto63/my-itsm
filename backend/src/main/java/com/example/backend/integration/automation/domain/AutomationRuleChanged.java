package com.example.backend.integration.automation.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.shared.domain.ChangeKind;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record AutomationRuleChanged(
        User actor, ItServiceKey itService, String rule, ChangeKind kind, List<SettingChange> changes) {}
