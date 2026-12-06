package com.example.backend.servicedesk.request.web;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.platform.itservice.domain.FieldId;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

record SubmitRequestRequest(
        @NotNull UUID requestTypeId,
        @NotNull String summary,
        @NotNull String details,
        @NotNull Map<UUID, @NotNull String> answers,
        @Nullable UUID sharedWith,
        @Nullable List<@NotNull UUID> attachmentIds,
        @Nullable List<@NotNull UUID> assetIds) {

    Set<AssetId> assets() {
        return assetIds == null ? Set.of() : assetIds.stream().map(AssetId::new).collect(Collectors.toSet());
    }

    Map<FieldId, String> values() {
        return answers.entrySet().stream()
                .collect(Collectors.toMap(entry -> new FieldId(entry.getKey()), Map.Entry::getValue));
    }
}
