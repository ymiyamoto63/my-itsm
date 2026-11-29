package com.example.backend.identity.domain;

import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record AccountChanged(User actor, User account, List<SettingChange> changes) {}
