package com.example.backend.itsm.maintenancewindow.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;

public record MaintenanceWindowsChanged(User actor, String company, SettingChange change) {}
