package com.example.backend.link.web;

import com.example.backend.link.domain.LinkKind;
import jakarta.validation.constraints.NotNull;

record LinkRequest(@NotNull LinkKind kind, @NotNull String target, boolean closeAsDuplicate) {}
