package com.example.backend.shared.domain;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public enum FilePreview {
    PDF,
    IMAGE,
    TEXT;

    private static final String UNKNOWN_TYPE = "application/octet-stream";
    private static final Map<String, FilePreview> BY_TYPE = Map.of(
            "application/pdf", PDF,
            "image/png", IMAGE,
            "image/jpeg", IMAGE,
            "image/gif", IMAGE,
            "image/webp", IMAGE,
            "text/plain", TEXT,
            "text/csv", TEXT,
            "text/markdown", TEXT);
    private static final Map<String, String> IMAGE_TYPES = Map.of(
            "png", "image/png", "jpg", "image/jpeg", "jpeg", "image/jpeg", "gif", "image/gif", "webp", "image/webp");
    private static final Set<String> TEXT_EXTENSIONS = Set.of("txt", "md", "csv", "tsv", "log");
    private static final Charset SHIFT_JIS = Charset.forName("windows-31j");

    public static Optional<FilePreview> of(String contentType, String fileName) {
        String type = essence(contentType);
        if (type.equals("application/x-zip") && fileName.length() > 100) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_TYPE.get(type)).or(() -> fromExtension(type, extensionOf(fileName)));
    }

    private static String essence(String contentType) {
        return contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
    }

    private static Optional<FilePreview> fromExtension(String contentType, String extension) {
        if (!contentType.equals(UNKNOWN_TYPE) && !contentType.isEmpty()) {
            return Optional.empty();
        }
        if (extension.equals("pdf")) {
            return Optional.of(PDF);
        }
        if (IMAGE_TYPES.containsKey(extension)) {
            return Optional.of(IMAGE);
        }
        return TEXT_EXTENSIONS.contains(extension) ? Optional.of(TEXT) : Optional.empty();
    }

    public String mediaType(String contentType, String fileName) {
        return switch (this) {
            case PDF -> "application/pdf";
            case IMAGE ->
                BY_TYPE.containsKey(essence(contentType))
                        ? essence(contentType)
                        : IMAGE_TYPES.getOrDefault(extensionOf(fileName), UNKNOWN_TYPE);
            case TEXT -> "text/plain;charset=UTF-8";
        };
    }

    public String label() {
        return name().toLowerCase(Locale.ROOT) + " preview";
    }

    public boolean sandboxed() {
        return this != PDF;
    }

    public byte[] body(byte[] content) {
        if (this != TEXT) {
            return content;
        }
        return text(content).getBytes(StandardCharsets.UTF_8);
    }

    public static String text(byte[] content) {
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
        } catch (CharacterCodingException notUtf8) {
            return new String(content, SHIFT_JIS);
        }
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
