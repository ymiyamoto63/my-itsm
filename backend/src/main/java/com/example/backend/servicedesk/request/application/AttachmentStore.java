package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.FileUpload;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class AttachmentStore {

    private final Attachments attachments;

    AttachmentStore(Attachments attachments) {
        this.attachments = attachments;
    }

    public Attachment save(UserId uploader, FileUpload file) {
        Attachment attachment =
                new Attachment(new AttachmentId(UUID.randomUUID()), file.fileName(), file.contentType(), file.size());
        attachments.deleteStalePending(uploader);
        attachments.store(uploader, attachment, file.content());
        return attachment;
    }
}
