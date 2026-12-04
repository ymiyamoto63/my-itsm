package com.example.backend.platform.branding.domain;

import com.example.backend.shared.domain.ImageFormat;
import com.example.backend.shared.domain.InvalidInputException;

public final class Logo {

    public static final int MAX_BYTES = 512 * 1024;

    private final ImageFormat format;
    private final byte[] image;

    private Logo(ImageFormat format, byte[] image) {
        this.format = format;
        this.image = image.clone();
    }

    public static Logo of(byte[] image) {
        if (image.length > MAX_BYTES) {
            throw new InvalidInputException("logo must be at most 512 KB");
        }
        return ImageFormat.of(image)
                .map(format -> new Logo(format, image))
                .orElseThrow(() -> new InvalidInputException("logo must be a PNG, JPEG, GIF or WebP image"));
    }

    public ImageFormat format() {
        return format;
    }

    public byte[] image() {
        return image.clone();
    }
}
