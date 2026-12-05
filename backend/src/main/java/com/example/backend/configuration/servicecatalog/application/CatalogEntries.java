package com.example.backend.configuration.servicecatalog.application;

import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CatalogEntries {

    List<CatalogEntry> findAll();

    Optional<CatalogEntry> find(ItServiceId id);

    Optional<CatalogEntry> findByKey(ItServiceKey key);

    List<CatalogEntry> findByIds(Set<ItServiceId> ids);

    void changeTier(ItServiceId id, ServiceTier tier);
}
