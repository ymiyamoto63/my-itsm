package com.example.backend.request.web;

import jakarta.validation.constraints.NotNull;

record CommentRequest(@NotNull String body, boolean internal) {}
