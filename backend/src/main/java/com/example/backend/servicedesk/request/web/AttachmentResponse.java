package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record AttachmentResponse(UUID id, String fileName, String contentType, int size, boolean image) {

    static AttachmentResponse of(Attachment attachment) {
        return new AttachmentResponse(
                attachment.id().value(),
                attachment.fileName(),
                attachment.contentType(),
                attachment.size(),
                attachment.isImage());
    }

    static List<AttachmentId> idsOf(@Nullable List<UUID> ids) {
        return ids == null ? List.of() : ids.stream().map(AttachmentId::new).toList();
    }
}
