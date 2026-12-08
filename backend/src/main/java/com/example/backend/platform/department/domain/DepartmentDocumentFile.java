package com.example.backend.platform.department.domain;

import java.util.Arrays;

public final class DepartmentDocumentFile {

    private final DepartmentDocument document;
    private final byte[] content;

    public DepartmentDocumentFile(DepartmentDocument document, byte[] content) {
        this.document = document;
        this.content = Arrays.copyOf(content, content.length);
    }

    public DepartmentDocument document() {
        return document;
    }

    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }
}
