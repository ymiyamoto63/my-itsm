package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.AttachmentId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class PendingAttachments {

    private final Attachments attachments;

    PendingAttachments(Attachments attachments) {
        this.attachments = attachments;
    }

    List<Attachment> claim(User uploader, List<AttachmentId> ids) {
        List<AttachmentId> distinct = ids.stream().distinct().toList();
        List<Attachment> found = attachments.findPending(uploader.id(), distinct);
        if (found.size() != distinct.size()) {
            throw new InvalidInputException("only files you uploaded and have not sent yet can be attached");
        }
        return found;
    }

    void attachToRequest(RequestId request, List<Attachment> files) {
        attachments.attachToRequest(request, files);
    }
}
