package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.DocumentUpload;

public interface DocumentReader {

    int TEXT_LIMIT = 200_000;

    String textOf(DocumentUpload upload);
}
