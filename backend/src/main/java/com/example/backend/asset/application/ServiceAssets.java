package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetRef;
import com.example.backend.servicecatalog.domain.ItServiceId;
import java.util.List;
import java.util.Set;

public interface ServiceAssets {

    List<AssetRef> findAssetsOf(ItServiceId service);

    Set<ItServiceId> findServicesOf(AssetId asset);

    void replace(ItServiceId service, Set<AssetId> assets);
}
