package com.example.backend.integration.notification.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record CustomerNoticeChanged(
        User actor, SupportDeskKey supportDesk, CustomerEvent event, boolean reset, List<SettingChange> changes) {}
