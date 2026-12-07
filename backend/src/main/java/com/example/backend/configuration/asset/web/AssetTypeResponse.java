package com.example.backend.configuration.asset.web;

import com.example.backend.configuration.asset.domain.AssetType;
import java.util.List;
import java.util.UUID;

record AssetTypeResponse(UUID id, String name, List<String> attributes) {

    static AssetTypeResponse of(AssetType type) {
        return new AssetTypeResponse(type.id().value(), type.name(), type.attributes());
    }
}
