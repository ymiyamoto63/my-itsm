package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.identity.domain.Participant;
import org.jspecify.annotations.Nullable;

public record ItService(
        ItServiceId id,
        ItServiceDraft draft,
        @Nullable Participant owner,
        @Nullable SupportDesk supportDesk) {}
