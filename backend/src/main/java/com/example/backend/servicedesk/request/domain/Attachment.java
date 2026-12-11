package com.example.backend.servicedesk.request.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public record Attachment(AttachmentId id, String fileName, String contentType, int size) {

    public static final int MAX_BYTES = 10 * 1024 * 1024;
    public static final int MAX_PER_COMMENT = 10;
    public static final int MAX_PENDING_PER_UPLOADER = 3 * MAX_PER_COMMENT;
    public static final String UNKNOWN_TYPE = "application/octet-stream";

    private static final Set<String> IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/gif", "image/webp");
    private static final Pattern MEDIA_TYPE = Pattern.compile("[a-z0-9][a-z0-9!#$&^_.+-]*/[a-z0-9][a-z0-9!#$&^_.+-]*");

    public Attachment {
        fileName = Text.required(fileName, "file name", 255).replaceAll("[\\p{Cntrl}/\\\\]", "_");
        contentType = mediaTypeOf(contentType);
        if (!fits(size)) {
            throw new InvalidInputException("a file must have 1 to " + MAX_BYTES + " bytes");
        }
    }

    public static boolean fits(int size) {
        return size > 0 && size <= MAX_BYTES;
    }

    public boolean isImage() {
        return IMAGE_TYPES.contains(contentType);
    }

    private static String mediaTypeOf(String contentType) {
        String type = contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        return MEDIA_TYPE.matcher(type).matches() ? type : UNKNOWN_TYPE;
    }
}
