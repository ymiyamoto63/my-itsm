package com.example.backend.request.web;

import com.example.backend.organization.domain.OrganizationId;
import com.example.backend.project.domain.FieldId;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

record SubmitRequestRequest(
        @NotNull UUID requestTypeId,
        @NotNull String summary,
        @NotNull String details,
        @NotNull Map<UUID, @NotNull String> answers,
        @Nullable UUID sharedWith,
        @Nullable List<UUID> attachmentIds) {

    @Nullable
    OrganizationId organization() {
        return sharedWith == null ? null : new OrganizationId(sharedWith);
    }

    Map<FieldId, String> values() {
        return answers.entrySet().stream()
                .collect(Collectors.toMap(entry -> new FieldId(entry.getKey()), Map.Entry::getValue));
    }
}
