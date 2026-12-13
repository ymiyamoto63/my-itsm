package com.example.backend.servicedesk.servicefile.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TextDocumentReaderTest {

    private static final String UNKNOWN = "application/octet-stream";

    private final TextDocumentReader reader = new TextDocumentReader();

    @Test
    void readsTextFilesByTheirExtensionWhenTheTypeIsUnknown() {
        assertThat(reader.textOf("Notes.MD", UNKNOWN, utf8())).isEqualTo("手順");
        assertThat(reader.textOf(".md", UNKNOWN, utf8())).isEqualTo("手順");
        assertThat(reader.textOf("md", UNKNOWN, utf8())).isEmpty();
        assertThat(reader.textOf("photo.png", UNKNOWN, utf8())).isEmpty();
    }

    @Test
    void readsTextInShiftJisAndTheTypeWithItsParameters() {
        assertThat(reader.textOf("a.txt", "text/plain", "手順".getBytes(Charset.forName("windows-31j"))))
                .isEqualTo("手順");
        assertThat(reader.textOf("a", "Text/Plain; charset=UTF-8", utf8())).isEqualTo("手順");
    }

    private static byte[] utf8() {
        return "手順".getBytes(StandardCharsets.UTF_8);
    }
}
