package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.ImpactedAsset;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.itservice.domain.ItServiceId;
import java.util.List;
import java.util.Set;

public interface Impacts {

    List<ImpactedAsset> dependentsOf(AssetId asset, CustomerReach reach, int depth, int limit);

    Set<ItServiceId> servicesAffectedBy(Set<AssetId> assets, int depth);
}
