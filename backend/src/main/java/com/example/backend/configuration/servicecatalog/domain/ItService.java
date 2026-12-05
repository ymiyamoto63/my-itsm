package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.identity.domain.Participant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record ItService(
        ItServiceId id,
        ItServiceDraft draft,
        List<Participant> owners,
        @Nullable SupportDesk supportDesk) {

    public ItService {
        owners = List.copyOf(owners);
    }
}
