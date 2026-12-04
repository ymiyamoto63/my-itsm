package com.example.backend.servicedesk.request.domain;

import java.util.Arrays;

public final class AttachmentFile {

    private final Attachment attachment;
    private final byte[] content;

    public AttachmentFile(Attachment attachment, byte[] content) {
        this.attachment = attachment;
        this.content = Arrays.copyOf(content, content.length);
    }

    public Attachment attachment() {
        return attachment;
    }

    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }
}
