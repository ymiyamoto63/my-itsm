package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.domain.AttachmentFile;
import com.example.backend.servicedesk.request.domain.RequestKey;
import org.jspecify.annotations.Nullable;

public record StoredAttachment(
        AttachmentFile file, UserId uploader, @Nullable RequestKey request, boolean onTheRequest) {

    boolean isPendingFor(User viewer) {
        return request == null && uploader.equals(viewer.id());
    }
}
