package com.example.backend.integration.intake.domain;

import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.shared.domain.Text;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record WebhookAlert(RequestContent content, Optional<String> key) {

    private static final int KEY_LIMIT = 255;

    public static WebhookAlert of(String summary, @Nullable String details, @Nullable String key) {
        return new WebhookAlert(
                new RequestContent(summary, details == null ? "" : details, List.of()),
                Optional.ofNullable(key)
                        .map(value -> Text.optional(value, "key", KEY_LIMIT))
                        .filter(value -> !value.isEmpty()));
    }

    public String comment() {
        return content.details().isEmpty() ? content.summary() : content.summary() + "\n\n" + content.details();
    }
}
