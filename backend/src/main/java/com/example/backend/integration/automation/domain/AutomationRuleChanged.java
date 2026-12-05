package com.example.backend.integration.automation.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.domain.ChangeKind;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record AutomationRuleChanged(
        User actor, SupportDeskKey supportDesk, String rule, ChangeKind kind, List<SettingChange> changes) {}
