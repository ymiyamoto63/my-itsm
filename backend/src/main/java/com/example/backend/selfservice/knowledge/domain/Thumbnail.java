package com.example.backend.selfservice.knowledge.domain;

import com.example.backend.shared.domain.ImageFormat;
import com.example.backend.shared.domain.InvalidInputException;

public final class Thumbnail {

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    private final ImageFormat format;
    private final byte[] image;

    private Thumbnail(ImageFormat format, byte[] image) {
        this.format = format;
        this.image = image.clone();
    }

    public static Thumbnail of(byte[] image) {
        if (image.length > MAX_BYTES) {
            throw new InvalidInputException("thumbnail must be at most 2 MB");
        }
        return ImageFormat.of(image)
                .map(format -> new Thumbnail(format, image))
                .orElseThrow(() -> new InvalidInputException("thumbnail must be a PNG, JPEG, GIF or WebP image"));
    }

    public ImageFormat format() {
        return format;
    }

    public byte[] image() {
        return image.clone();
    }
}
