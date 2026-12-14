package com.example.backend.selfservice.knowledge.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.ImageFormat;
import com.example.backend.shared.domain.InvalidInputException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ThumbnailTest {

    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    static final byte[] GIF = ascii("GIF89a");
    static final byte[] WEBP = ascii("RIFF\0\0\0\0WEBPVP8 ");

    @Test
    @Requirement(id = "R69-0-368")
    void recognisesImagesByTheirFirstBytes() {
        assertThat(Thumbnail.of(PNG).format()).isEqualTo(ImageFormat.PNG);
        assertThat(Thumbnail.of(JPEG).format()).isEqualTo(ImageFormat.JPEG);
        assertThat(Thumbnail.of(GIF).format()).isEqualTo(ImageFormat.GIF);
        assertThat(Thumbnail.of(WEBP).format()).isEqualTo(ImageFormat.WEBP);
        assertThat(ImageFormat.PNG.mediaType()).isEqualTo("image/png");
        assertThat(ImageFormat.JPEG.mediaType()).isEqualTo("image/jpeg");
        assertThat(ImageFormat.GIF.mediaType()).isEqualTo("image/gif");
        assertThat(ImageFormat.WEBP.mediaType()).isEqualTo("image/webp");
    }

    @Test
    @Requirement(id = "R69-0-368")
    void rejectsAnythingElse() {
        assertThat(ImageFormat.of(new byte[0])).isEmpty();
        assertThat(ImageFormat.of(Arrays.copyOf(JPEG, 2))).isEmpty();
        assertThat(ImageFormat.of(Arrays.copyOf(PNG, 7))).isEmpty();
        assertThat(ImageFormat.of(ascii("RIFF\0\0\0\0WEB"))).isEmpty();
        assertThat(ImageFormat.of(ascii("RIFX\0\0\0\0WEBP"))).isEmpty();
        assertThat(ImageFormat.of(ascii("RIFF\0\0\0\0WAVE"))).isEmpty();
        assertThat(ImageFormat.of(ascii("<svg xmlns=\"http://www.w3.org/2000/svg\"/>")))
                .isEmpty();
        byte[] almostPng = PNG.clone();
        almostPng[7] = 0;
        assertThat(ImageFormat.of(almostPng)).isEmpty();
        assertThatThrownBy(() -> Thumbnail.of(ascii("GIF")))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("thumbnail must be a PNG, JPEG, GIF or WebP image");
    }

    @Test
    @Requirement(id = "R69-0-368")
    void isAtMostTwoMegabytes() {
        assertThat(Thumbnail.of(Arrays.copyOf(PNG, Thumbnail.MAX_BYTES)).image())
                .hasSize(2 * 1024 * 1024);
        assertThatThrownBy(() -> Thumbnail.of(Arrays.copyOf(PNG, Thumbnail.MAX_BYTES + 1)))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("thumbnail must be at most 2 MB");
    }

    @Test
    @Requirement(id = "R69-0-368")
    void keepsItsOwnCopyOfTheImage() {
        byte[] given = PNG.clone();
        Thumbnail thumbnail = Thumbnail.of(given);
        given[9] = 1;
        thumbnail.image()[9] = 2;
        assertThat(thumbnail.image()).isEqualTo(PNG);
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }
}
