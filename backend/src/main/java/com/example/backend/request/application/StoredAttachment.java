package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.AttachmentFile;
import com.example.backend.request.domain.RequestKey;
import org.jspecify.annotations.Nullable;

public record StoredAttachment(
        AttachmentFile file, UserId uploader, @Nullable RequestKey request, boolean onTheRequest) {

    boolean isPendingFor(User viewer) {
        return request == null && uploader.equals(viewer.id());
    }
}
