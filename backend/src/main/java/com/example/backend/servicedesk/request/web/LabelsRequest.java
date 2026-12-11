package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Seen;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;

record LabelsRequest(
        @NotNull List<@NotNull String> labels,
        @Valid @Nullable SeenLabels seen) {

    record SeenLabels(@NotNull List<@NotNull String> labels) {}

    Labels toLabels() {
        return Labels.of(labels);
    }

    @Nullable
    Seen<Labels> seenLabels() {
        return seen == null ? null : new Seen<>(Labels.of(seen.labels()));
    }
}
