package com.example.backend.alerting.alert.domain;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record IncomingAlert(
        String message, String description, Optional<String> alias, Priority priority, boolean resolved) {

    static final int MESSAGE_LIMIT = 200;
    static final int DESCRIPTION_LIMIT = 10_000;
    static final int ALIAS_LIMIT = 255;

    public static IncomingAlert of(
            String message,
            @Nullable String description,
            @Nullable String alias,
            @Nullable String priority,
            boolean resolved) {
        Optional<String> key = Optional.ofNullable(alias)
                .map(value -> Text.optional(value, "key", ALIAS_LIMIT))
                .filter(value -> !value.isEmpty());
        if (resolved && key.isEmpty()) {
            throw new InvalidInputException("a resolved alert needs the key of the alert it resolves");
        }
        return new IncomingAlert(
                Text.required(message, "summary", MESSAGE_LIMIT),
                Text.optional(description == null ? "" : description, "details", DESCRIPTION_LIMIT),
                key,
                priority == null ? Priority.MEDIUM : priorityOf(priority),
                resolved);
    }

    private static Priority priorityOf(String value) {
        String name = value.strip().toUpperCase(Locale.ROOT);
        Priority[] priorities = Priority.values();
        if (name.matches("P[1-5]")) {
            return priorities[name.charAt(1) - '1'];
        }
        return Arrays.stream(priorities)
                .filter(priority -> priority.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException(
                        "priority must be P1 to P5 or one of " + Arrays.toString(priorities)));
    }
}
