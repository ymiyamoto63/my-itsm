package com.example.backend.analytics.audit.web;

import com.example.backend.analytics.audit.application.AuditHistory;
import com.example.backend.analytics.audit.application.AuditPage;
import com.example.backend.analytics.audit.domain.AuditAction;
import com.example.backend.analytics.audit.domain.AuditArea;
import com.example.backend.analytics.audit.domain.AuditEntry;
import com.example.backend.analytics.audit.domain.AuditEntryId;
import com.example.backend.shared.domain.SettingChange;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AuditLogController {

    record ActorResponse(UUID id, String displayName) {}

    record EntryResponse(
            UUID id,
            Instant occurredAt,
            ActorResponse actor,
            AuditAction action,
            String subject,
            List<SettingChange> changes) {

        static EntryResponse of(AuditEntry entry) {
            return new EntryResponse(
                    entry.id().value(),
                    entry.occurredAt(),
                    new ActorResponse(entry.actor().id().value(), entry.actor().displayName()),
                    entry.action(),
                    entry.subject(),
                    entry.changes());
        }
    }

    record PageResponse(
            List<EntryResponse> entries, @Nullable UUID next) {

        static PageResponse of(AuditPage page) {
            AuditEntryId next = page.next();
            return new PageResponse(
                    page.entries().stream().map(EntryResponse::of).toList(), next == null ? null : next.value());
        }
    }

    private final AuditHistory history;

    AuditLogController(AuditHistory history) {
        this.history = history;
    }

    @GetMapping("/api/audit-log")
    PageResponse page(
            @RequestParam(required = false) @Nullable AuditArea area,
            @RequestParam(required = false) @Nullable UUID before) {
        return PageResponse.of(history.page(area, before == null ? null : new AuditEntryId(before)));
    }
}
