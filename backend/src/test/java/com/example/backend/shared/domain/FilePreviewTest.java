package com.example.backend.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FilePreviewTest {

    @Test
    void choosesThePreviewByTheTypeAndByTheExtensionOnlyWhenTheTypeIsUnknown() {
        assertThat(FilePreview.of("application/pdf", "a.bin")).contains(FilePreview.PDF);
        assertThat(FilePreview.of("application/octet-stream", "a.pdf")).contains(FilePreview.PDF);
        assertThat(FilePreview.of("application/octet-stream", "a.JPG")).contains(FilePreview.IMAGE);
        assertThat(FilePreview.of("image/webp", "a.webp")).contains(FilePreview.IMAGE);
        assertThat(FilePreview.of("application/octet-stream", "a.md")).contains(FilePreview.TEXT);
        assertThat(FilePreview.of("application/octet-stream", ".csv")).contains(FilePreview.TEXT);
        assertThat(FilePreview.of("application/octet-stream", ".txt")).contains(FilePreview.TEXT);
        assertThat(FilePreview.of("text/csv", "a.csv")).contains(FilePreview.TEXT);
        assertThat(FilePreview.of("Text/Plain; charset=Shift_JIS", "a")).contains(FilePreview.TEXT);
        assertThat(FilePreview.of("", "a.png")).contains(FilePreview.IMAGE);
        assertThat(FilePreview.of("text/html", "a.txt")).isEmpty();
        assertThat(FilePreview.of("application/x-msdownload", "a.pdf")).isEmpty();
        assertThat(FilePreview.of("image/svg+xml", "a.svg")).isEmpty();
        assertThat(FilePreview.of("application/octet-stream", "README")).isEmpty();
    }

    @Test
    void servesOnlyItsOwnMediaTypesAndSandboxesAllButPdf() {
        assertThat(FilePreview.PDF.mediaType("application/octet-stream", "a.pdf"))
                .isEqualTo("application/pdf");
        assertThat(FilePreview.IMAGE.mediaType("application/octet-stream", "a.jpeg"))
                .isEqualTo("image/jpeg");
        assertThat(FilePreview.IMAGE.mediaType("image/GIF; x=1", "a.png")).isEqualTo("image/gif");
        assertThat(FilePreview.TEXT.mediaType("text/csv", "a.csv")).isEqualTo("text/plain;charset=UTF-8");
        assertThat(FilePreview.PDF.sandboxed()).isFalse();
        assertThat(FilePreview.IMAGE.sandboxed()).isTrue();
        assertThat(FilePreview.TEXT.sandboxed()).isTrue();
    }

    @Test
    void readsTextAsUtf8OrShiftJisAndLeavesOtherContentAlone() {
        byte[] shiftJis = "手順".getBytes(Charset.forName("windows-31j"));
        assertThat(FilePreview.TEXT.body(shiftJis)).isEqualTo("手順".getBytes(StandardCharsets.UTF_8));
        assertThat(FilePreview.TEXT.body("手順".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo("手順".getBytes(StandardCharsets.UTF_8));
        assertThat(FilePreview.IMAGE.body(shiftJis)).isEqualTo(shiftJis);
    }
}
