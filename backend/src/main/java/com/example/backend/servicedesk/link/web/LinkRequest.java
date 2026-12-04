package com.example.backend.servicedesk.link.web;

import com.example.backend.servicedesk.link.domain.LinkKind;
import jakarta.validation.constraints.NotNull;

record LinkRequest(@NotNull LinkKind kind, @NotNull String target, boolean closeAsDuplicate) {}
