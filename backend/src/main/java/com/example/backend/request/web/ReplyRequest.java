package com.example.backend.request.web;

import jakarta.validation.constraints.NotNull;

record ReplyRequest(@NotNull String body) {}
