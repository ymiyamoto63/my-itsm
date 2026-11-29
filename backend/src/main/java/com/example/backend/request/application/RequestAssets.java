package com.example.backend.request.application;

import com.example.backend.asset.domain.AssetId;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import java.util.List;
import java.util.Set;

public interface RequestAssets {

    List<AssetId> findAssetsOf(RequestId request);

    void replace(RequestId request, Set<AssetId> assets);

    List<RequestKey> findRequestsUsing(AssetId asset);
}
