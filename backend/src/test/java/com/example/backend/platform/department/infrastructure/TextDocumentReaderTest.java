package com.example.backend.platform.department.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.platform.department.domain.DocumentUpload;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TextDocumentReaderTest {

    private final TextDocumentReader reader = new TextDocumentReader();

    @Test
    void readsTextFilesByTheirExtensionWhenTheTypeIsUnknown() {
        assertThat(reader.textOf(upload("Notes.MD"))).isEqualTo("手順");
        assertThat(reader.textOf(upload(".md"))).isEqualTo("手順");
        assertThat(reader.textOf(upload("md"))).isEmpty();
        assertThat(reader.textOf(upload("photo.png"))).isEmpty();
    }

    private static DocumentUpload upload(String fileName) {
        return new DocumentUpload("", fileName, DocumentUpload.UNKNOWN_TYPE, "手順".getBytes(StandardCharsets.UTF_8));
    }
}
