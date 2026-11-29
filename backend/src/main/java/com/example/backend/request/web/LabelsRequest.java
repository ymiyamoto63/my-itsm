package com.example.backend.request.web;

import com.example.backend.request.domain.Labels;
import jakarta.validation.constraints.NotNull;
import java.util.List;

record LabelsRequest(@NotNull List<@NotNull String> labels) {

    Labels toLabels() {
        return Labels.of(labels);
    }
}
