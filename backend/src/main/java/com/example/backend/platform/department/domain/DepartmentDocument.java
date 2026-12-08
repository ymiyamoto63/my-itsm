package com.example.backend.platform.department.domain;

import com.example.backend.platform.identity.domain.Participant;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record DepartmentDocument(
        DepartmentDocumentId id,
        DepartmentId department,
        String title,
        String fileName,
        String contentType,
        int size,
        boolean readable,
        @Nullable Participant uploader,
        Instant uploadedAt) {}
