package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.ImpactedAsset;
import com.example.backend.servicecatalog.domain.ItServiceId;
import java.util.List;
import java.util.Set;

public interface Impacts {

    List<ImpactedAsset> dependentsOf(AssetId asset, int depth, int limit);

    Set<ItServiceId> servicesAffectedBy(Set<AssetId> assets, int depth);
}
