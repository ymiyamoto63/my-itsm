package com.example.backend.asset.domain;

import com.example.backend.servicecatalog.domain.ItService;
import java.util.List;

public record Impact(List<ImpactedAsset> assets, boolean truncated, List<ItService> services) {

    public Impact {
        assets = List.copyOf(assets);
        services = List.copyOf(services);
    }
}
