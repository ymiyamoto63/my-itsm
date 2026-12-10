package com.example.backend.servicedesk.servicefile.domain;

import java.util.Arrays;

public final class ServiceFileContent {

    private final ServiceFile file;
    private final byte[] content;

    public ServiceFileContent(ServiceFile file, byte[] content) {
        this.file = file;
        this.content = Arrays.copyOf(content, content.length);
    }

    public ServiceFile file() {
        return file;
    }

    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }
}
