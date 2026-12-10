package com.example.backend.platform.department.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.InvalidInputException;
import org.junit.jupiter.api.Test;

class DocumentUploadTest {

    @Test
    void acceptsFilesUpToTheLimitInclusive() {
        assertThat(new DocumentUpload("", "big.bin", "", new byte[DocumentUpload.MAX_BYTES]).content())
                .hasSize(DocumentUpload.MAX_BYTES);
        assertThatThrownBy(() -> new DocumentUpload("", "big.bin", "", new byte[DocumentUpload.MAX_BYTES + 1]))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new DocumentUpload("", "empty.bin", "", new byte[0]))
                .isInstanceOf(InvalidInputException.class);
    }
}
