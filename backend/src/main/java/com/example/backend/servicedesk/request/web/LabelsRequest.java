package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.Labels;
import jakarta.validation.constraints.NotNull;
import java.util.List;

record LabelsRequest(@NotNull List<@NotNull String> labels) {

    Labels toLabels() {
        return Labels.of(labels);
    }
}
