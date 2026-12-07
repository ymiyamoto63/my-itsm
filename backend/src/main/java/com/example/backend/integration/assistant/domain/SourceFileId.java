package com.example.backend.integration.assistant.domain;

import com.example.backend.shared.domain.NotFoundException;
import java.util.regex.Pattern;

public record SourceFileId(String value) {

    private static final Pattern SHAPE = Pattern.compile("^[0-9a-f]{64}$");

    public SourceFileId {
        if (!SHAPE.matcher(value).matches()) {
            throw new NotFoundException("no such file");
        }
    }
}
