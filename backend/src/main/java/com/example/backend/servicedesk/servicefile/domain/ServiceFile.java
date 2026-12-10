package com.example.backend.servicedesk.servicefile.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.Reader;
import com.example.backend.platform.itservice.domain.Readership;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ServiceFile(
        ServiceFileId id,
        String title,
        String fileName,
        String contentType,
        int size,
        Readership readership,
        FileState state,
        @Nullable RequestKey approvalRequest,
        Participant uploader,
        Instant uploadedAt,
        @Nullable Instant expiresAt) {

    public boolean isShownTo(Reader reader, Instant now) {
        return reader.staff()
                || (state == FileState.PUBLISHED
                        && (expiresAt == null || now.isBefore(expiresAt))
                        && reader.isShown(readership.audience(), readership.customers()));
    }

    public boolean isUploadedBy(UserId user) {
        return uploader.id().equals(user);
    }
}
