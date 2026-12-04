package com.example.backend.servicedesk.request.application;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import java.util.Set;

public interface RequestAssets {

    List<AssetId> findAssetsOf(RequestId request);

    void replace(RequestId request, Set<AssetId> assets);

    List<RequestKey> findRequestsUsing(AssetId asset);
}
