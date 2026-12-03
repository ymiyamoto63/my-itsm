package com.example.backend.servicecatalog.domain;

import com.example.backend.identity.domain.Participant;
import org.jspecify.annotations.Nullable;

public record ItService(
        ItServiceId id, ItServiceDraft draft, @Nullable Participant owner) {}
