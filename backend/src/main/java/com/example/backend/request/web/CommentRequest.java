package com.example.backend.request.web;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record CommentRequest(
        @NotNull String body, boolean internal, @Nullable List<UUID> attachmentIds) {}
