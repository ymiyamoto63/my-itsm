package com.example.backend.servicedesk.retention.domain;

import java.time.Instant;

public record PurgeCutoffs(
        Instant requestsDoneBefore, Instant attachmentsUploadedBefore, Instant serviceFilesExpiredBefore) {}
