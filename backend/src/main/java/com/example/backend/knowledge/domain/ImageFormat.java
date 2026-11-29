package com.example.backend.knowledge.domain;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

public enum ImageFormat {
    PNG("image/png", "\u0089PNG\r\n\u001A\n"),
    JPEG("image/jpeg", "ÿØÿ"),
    GIF("image/gif", "GIF8"),
    WEBP("image/webp", "RIFF", "WEBP");

    private static final int WEBP_TYPE_OFFSET = 8;

    private final String mediaType;
    private final String signature;
    private final String riffType;

    ImageFormat(String mediaType, String signature) {
        this(mediaType, signature, "");
    }

    ImageFormat(String mediaType, String signature, String riffType) {
        this.mediaType = mediaType;
        this.signature = signature;
        this.riffType = riffType;
    }

    public String mediaType() {
        return mediaType;
    }

    public static Optional<ImageFormat> of(byte[] image) {
        return Arrays.stream(values()).filter(format -> format.matches(image)).findFirst();
    }

    private boolean matches(byte[] image) {
        return has(image, 0, signature) && (riffType.isEmpty() || has(image, WEBP_TYPE_OFFSET, riffType));
    }

    private static boolean has(byte[] image, int from, String expected) {
        return image.length >= from + expected.length()
                && new String(image, from, expected.length(), StandardCharsets.ISO_8859_1).equals(expected);
    }
}
