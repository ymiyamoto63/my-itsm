package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentFile;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.FileUpload;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class RequestAttachments {

    private final Attachments attachments;
    private final AttachmentStore store;
    private final RequestPortal portal;
    private final AgentScope scope;

    public RequestAttachments(Attachments attachments, AttachmentStore store, RequestPortal portal, AgentScope scope) {
        this.attachments = attachments;
        this.store = store;
        this.portal = portal;
        this.scope = scope;
    }

    @Transactional
    public Attachment upload(User uploader, FileUpload file) {
        attachments.deleteStalePending(uploader.id());
        if (attachments.countPending(uploader.id()) >= Attachment.MAX_PENDING_PER_UPLOADER) {
            throw new InvalidInputException("at most " + Attachment.MAX_PENDING_PER_UPLOADER
                    + " files may wait to be sent; send or remove some first");
        }
        return store.save(uploader.id(), file);
    }

    @Transactional(readOnly = true)
    public List<Attachment> ofRequest(User viewer, RequestKey key) {
        return attachments.findByRequest(portal.get(viewer, key).id());
    }

    @Transactional(readOnly = true)
    public AttachmentFile download(User viewer, AttachmentId id) {
        return attachments
                .find(id)
                .filter(stored -> stored.isPendingFor(viewer) || isVisible(stored, viewer))
                .map(StoredAttachment::file)
                .orElseThrow(() -> new NotFoundException("no attachment " + id.value()));
    }

    @Transactional(readOnly = true)
    public AttachmentFile preview(User viewer, AttachmentId id) {
        AttachmentFile file = download(viewer, id);
        if (!file.attachment().isImage()) {
            throw new NotFoundException("no preview of " + id.value());
        }
        return file;
    }

    private boolean isVisible(StoredAttachment stored, User viewer) {
        RequestKey request = stored.request();
        if (request == null || !scope.handles(viewer, request.itService())) {
            return false;
        }
        if (stored.onTheRequest()) {
            return portal.canSee(viewer, request);
        }
        AttachmentId id = stored.file().attachment().id();
        return portal.activity(viewer, request).stream()
                .map(Activity::change)
                .anyMatch(change -> change instanceof ActivityChange.Commented comment
                        && comment.attachments().stream()
                                .anyMatch(attachment -> attachment.id().equals(id)));
    }
}
