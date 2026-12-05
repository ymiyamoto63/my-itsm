package com.example.backend.configuration.servicecatalog.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.List;

public record CatalogEntry(
        ItServiceId id, ItServiceKey key, String name, String description, ServiceTier tier, List<Participant> owners) {

    public CatalogEntry {
        owners = List.copyOf(owners);
    }
}
