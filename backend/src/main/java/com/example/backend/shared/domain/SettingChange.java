package com.example.backend.shared.domain;

import java.util.Arrays;
import java.util.List;

public record SettingChange(String field, String before, String after) {

    public static List<SettingChange> differences(SettingChange... candidates) {
        return Arrays.stream(candidates)
                .filter(candidate -> !candidate.before().equals(candidate.after()))
                .toList();
    }
}
