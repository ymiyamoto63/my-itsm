package com.example.backend.servicedesk.retention.domain;

import java.time.Instant;
import java.time.LocalDate;

public record PurgeCutoffs(
        Instant requestsDoneBefore,
        Instant attachmentsUploadedBefore,
        Instant serviceFilesExpiredBefore,
        LocalDate contractsEndedBefore) {}
