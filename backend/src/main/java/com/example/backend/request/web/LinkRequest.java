package com.example.backend.request.web;

import com.example.backend.request.domain.LinkKind;
import jakarta.validation.constraints.NotNull;

record LinkRequest(@NotNull LinkKind kind, @NotNull String target, boolean closeAsDuplicate) {}
