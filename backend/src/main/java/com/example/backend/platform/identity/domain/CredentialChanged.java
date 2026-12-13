package com.example.backend.platform.identity.domain;

import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record CredentialChanged(User user, CredentialChange change, List<SettingChange> details) {}
