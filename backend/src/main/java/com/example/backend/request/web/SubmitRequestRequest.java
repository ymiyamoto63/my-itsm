package com.example.backend.request.web;

import com.example.backend.project.domain.FieldId;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

record SubmitRequestRequest(
        @NotNull UUID requestTypeId,
        @NotNull String summary,
        @NotNull String details,
        @NotNull Map<UUID, @NotNull String> answers) {

    Map<FieldId, String> values() {
        return answers.entrySet().stream()
                .collect(Collectors.toMap(entry -> new FieldId(entry.getKey()), Map.Entry::getValue));
    }
}
