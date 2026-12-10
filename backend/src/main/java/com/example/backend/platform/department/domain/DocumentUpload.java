package com.example.backend.platform.department.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

public final class DocumentUpload {

    public static final int MAX_BYTES = 10 * 1024 * 1024;
    public static final int TITLE_LIMIT = 200;
    public static final String UNKNOWN_TYPE = "application/octet-stream";

    private static final Pattern MEDIA_TYPE = Pattern.compile("[a-z0-9][a-z0-9!#$&^_.+-]*/[a-z0-9][a-z0-9!#$&^_.+-]*");

    private final String title;
    private final String fileName;
    private final String contentType;
    private final byte[] content;

    public DocumentUpload(String title, String fileName, String contentType, byte[] content) {
        this.fileName = Text.required(fileName, "file name", 255).replaceAll("[\\p{Cntrl}/\\\\]", "_");
        this.title = title.isBlank() ? this.fileName : Text.required(title, "title", TITLE_LIMIT);
        String type = contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        this.contentType = MEDIA_TYPE.matcher(type).matches() ? type : UNKNOWN_TYPE;
        if (content.length == 0 || content.length > MAX_BYTES) {
            throw new InvalidInputException("a document must have 1 to " + MAX_BYTES + " bytes");
        }
        this.content = Arrays.copyOf(content, content.length);
    }

    public String title() {
        return title;
    }

    public String fileName() {
        return fileName;
    }

    public String contentType() {
        return contentType;
    }

    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }

    public int size() {
        return content.length;
    }
}
