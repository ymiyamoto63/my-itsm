package com.example.backend.platform.identity.domain;

import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record AccountChanged(User actor, User account, List<SettingChange> changes) {}
