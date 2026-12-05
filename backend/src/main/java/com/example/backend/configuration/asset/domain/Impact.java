package com.example.backend.configuration.asset.domain;

import com.example.backend.configuration.servicecatalog.domain.CatalogEntry;
import java.util.List;

public record Impact(List<ImpactedAsset> assets, boolean truncated, List<CatalogEntry> services) {

    public Impact {
        assets = List.copyOf(assets);
        services = List.copyOf(services);
    }
}
