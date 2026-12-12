package com.example.backend.servicedesk.servicefile.web;

import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.Readership;
import com.example.backend.servicedesk.servicefile.domain.FileKind;
import com.example.backend.servicedesk.servicefile.domain.ServiceFileDraft;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ServiceFileRequest(
        @NotNull UUID attachmentId,
        @NotNull String title,
        @NotNull FileKind kind,
        @NotNull Audience audience,
        @NotNull List<@NotNull @Valid FileCustomer> customers,
        @Nullable Instant expiresAt) {

    ServiceFileDraft toDraft() {
        return new ServiceFileDraft(
                title,
                kind,
                new Readership(
                        audience, customers.stream().map(FileCustomer::ref).toList()),
                expiresAt);
    }
}
