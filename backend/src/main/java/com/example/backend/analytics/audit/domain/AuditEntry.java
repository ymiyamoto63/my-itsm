package com.example.backend.analytics.audit.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.time.Instant;
import java.util.List;

public record AuditEntry(
        AuditEntryId id,
        Instant occurredAt,
        User actor,
        AuditAction action,
        String subject,
        List<SettingChange> changes) {

    public AuditEntry {
        changes = List.copyOf(changes);
    }
}
