package com.example.backend.servicedesk.request.web;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record ReplyRequest(@NotNull String body, @Nullable List<@NotNull UUID> attachmentIds) {}
