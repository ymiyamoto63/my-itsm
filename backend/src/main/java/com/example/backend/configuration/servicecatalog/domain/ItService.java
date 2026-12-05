package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.List;

public record ItService(
        ItServiceId id,
        SupportDeskKey key,
        String name,
        String description,
        ServiceTier tier,
        List<Participant> owners) {

    public ItService {
        owners = List.copyOf(owners);
    }
}
