package com.example.backend.integration.digest.domain;

import java.util.List;

public record DigestSection(String title, List<DigestLine> lines) {

    public static final int SHOWN_LINES = 30;

    public DigestSection {
        lines = List.copyOf(lines);
    }
}
