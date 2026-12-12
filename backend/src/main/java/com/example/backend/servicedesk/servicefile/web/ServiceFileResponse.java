package com.example.backend.servicedesk.servicefile.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.servicefile.domain.FileKind;
import com.example.backend.servicedesk.servicefile.domain.FileState;
import com.example.backend.servicedesk.servicefile.domain.ServiceFile;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ServiceFileResponse(
        UUID id,
        String title,
        FileKind kind,
        String fileName,
        String contentType,
        int size,
        boolean previewable,
        Audience audience,
        List<FileCustomer> customers,
        FileState state,
        @Nullable String approvalRequest,
        @Nullable String uploader,
        Instant uploadedAt,
        @Nullable Instant expiresAt) {

    static ServiceFileResponse of(ServiceFile file, User viewer) {
        boolean staff = viewer.role().isStaff();
        RequestKey request = file.approvalRequest();
        return new ServiceFileResponse(
                file.id().value(),
                file.title(),
                file.kind(),
                file.fileName(),
                file.contentType(),
                file.size(),
                file.preview().isPresent(),
                file.readership().audience(),
                staff
                        ? file.readership().customers().stream()
                                .map(FileCustomer::of)
                                .toList()
                        : List.of(),
                file.state(),
                staff && request != null ? request.value() : null,
                staff ? file.uploader().displayName() : null,
                file.uploadedAt(),
                file.expiresAt());
    }
}
