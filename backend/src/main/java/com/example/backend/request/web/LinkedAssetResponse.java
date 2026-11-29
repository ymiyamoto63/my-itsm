package com.example.backend.request.web;

import com.example.backend.asset.domain.Asset;
import java.util.UUID;

record LinkedAssetResponse(UUID id, String name, String typeName) {

    static LinkedAssetResponse of(Asset asset) {
        return new LinkedAssetResponse(asset.id().value(), asset.name(), asset.typeName());
    }
}
