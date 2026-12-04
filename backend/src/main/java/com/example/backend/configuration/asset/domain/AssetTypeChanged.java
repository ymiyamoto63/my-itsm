package com.example.backend.configuration.asset.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.ChangeKind;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record AssetTypeChanged(User actor, String type, ChangeKind kind, List<SettingChange> changes) {}
