package com.example.backend.servicedesk.request.domain;

import java.util.Arrays;

public final class FileUpload {

    private final String fileName;
    private final String contentType;
    private final byte[] content;

    public FileUpload(String fileName, String contentType, byte[] content) {
        this.fileName = fileName;
        this.contentType = contentType;
        this.content = Arrays.copyOf(content, content.length);
    }

    public String fileName() {
        return fileName;
    }

    public String contentType() {
        return contentType;
    }

    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }

    public int size() {
        return content.length;
    }

    public boolean fitsTheLimit() {
        return Attachment.fits(content.length);
    }
}
