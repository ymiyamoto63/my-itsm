package com.example.backend.analytics.audit.application;

import com.example.backend.analytics.audit.domain.AuditAction;
import com.example.backend.analytics.audit.domain.AuditEntry;
import com.example.backend.analytics.audit.domain.AuditEntryId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;

public interface AuditLog {

    void record(User actor, AuditAction action, String subject, List<SettingChange> changes);

    List<AuditEntry> find(Collection<AuditAction> actions, @Nullable AuditEntryId before, int limit);
}
