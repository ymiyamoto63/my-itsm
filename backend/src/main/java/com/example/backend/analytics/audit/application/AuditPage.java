package com.example.backend.analytics.audit.application;

import com.example.backend.analytics.audit.domain.AuditEntry;
import com.example.backend.analytics.audit.domain.AuditEntryId;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record AuditPage(List<AuditEntry> entries, @Nullable AuditEntryId next) {}
