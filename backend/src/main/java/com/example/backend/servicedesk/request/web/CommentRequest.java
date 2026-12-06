package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.UserId;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record CommentRequest(
        @NotNull String body,
        boolean internal,
        @Nullable List<@NotNull UUID> attachmentIds,
        @Nullable List<@NotNull UUID> mentionIds) {

    List<UserId> mentioned() {
        return mentionIds == null
                ? List.of()
                : mentionIds.stream().map(UserId::new).toList();
    }
}
