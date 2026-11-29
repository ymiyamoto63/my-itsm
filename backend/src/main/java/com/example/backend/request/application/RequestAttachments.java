package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Attachment;
import com.example.backend.request.domain.AttachmentFile;
import com.example.backend.request.domain.AttachmentId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.NotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class RequestAttachments {

    private final Attachments attachments;
    private final RequestPortal portal;

    public RequestAttachments(Attachments attachments, RequestPortal portal) {
        this.attachments = attachments;
        this.portal = portal;
    }

    @Transactional
    public Attachment upload(User uploader, String fileName, String contentType, byte[] content) {
        Attachment attachment =
                new Attachment(new AttachmentId(UUID.randomUUID()), fileName, contentType, content.length);
        attachments.deleteStalePending(uploader.id());
        attachments.store(uploader.id(), attachment, content);
        return attachment;
    }

    @Transactional(readOnly = true)
    public AttachmentFile download(User viewer, AttachmentId id) {
        return attachments
                .find(id)
                .filter(stored -> stored.isPendingFor(viewer) || isOnAVisibleComment(stored, viewer))
                .map(StoredAttachment::file)
                .orElseThrow(() -> new NotFoundException("no attachment " + id.value()));
    }

    private boolean isOnAVisibleComment(StoredAttachment stored, User viewer) {
        RequestKey request = stored.request();
        AttachmentId id = stored.file().attachment().id();
        return request != null
                && portal.activity(viewer, request).stream()
                        .map(Activity::change)
                        .anyMatch(change -> change instanceof ActivityChange.Commented comment
                                && comment.attachments().stream()
                                        .anyMatch(attachment -> attachment.id().equals(id)));
    }
}
