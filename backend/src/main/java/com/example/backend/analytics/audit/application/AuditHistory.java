package com.example.backend.analytics.audit.application;

import com.example.backend.analytics.audit.domain.AuditAction;
import com.example.backend.analytics.audit.domain.AuditArea;
import com.example.backend.analytics.audit.domain.AuditEntry;
import com.example.backend.analytics.audit.domain.AuditEntryId;
import com.example.backend.shared.application.AdminOnly;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class AuditHistory {

    public static final int PAGE_SIZE = 50;

    private final AuditLog log;

    public AuditHistory(AuditLog log) {
        this.log = log;
    }

    @Transactional(readOnly = true)
    public AuditPage page(@Nullable AuditArea area, @Nullable AuditEntryId before) {
        List<AuditAction> actions = area == null ? List.of(AuditAction.values()) : AuditAction.in(area);
        List<AuditEntry> found = log.find(actions, before, PAGE_SIZE + 1);
        if (found.size() <= PAGE_SIZE) {
            return new AuditPage(found, null);
        }
        List<AuditEntry> page = found.subList(0, PAGE_SIZE);
        return new AuditPage(page, page.getLast().id());
    }
}
