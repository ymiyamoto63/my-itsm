package com.example.backend.audit.application;

import com.example.backend.audit.domain.AuditEntry;
import com.example.backend.audit.domain.AuditEntryId;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record AuditPage(List<AuditEntry> entries, @Nullable AuditEntryId next) {}
