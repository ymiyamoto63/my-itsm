package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;
import java.util.Optional;

public interface Attachments {

    void store(UserId uploader, Attachment attachment, byte[] content);

    void deleteStalePending(UserId uploader);

    int countPending(UserId uploader);

    void deletePending(UserId uploader, AttachmentId id);

    List<Attachment> findPending(UserId uploader, List<AttachmentId> ids);

    Optional<StoredAttachment> find(AttachmentId id);

    void attachToRequest(RequestId request, List<Attachment> attachments);

    List<Attachment> findByRequest(RequestId request);
}
