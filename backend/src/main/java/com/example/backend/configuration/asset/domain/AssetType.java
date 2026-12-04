package com.example.backend.configuration.asset.domain;

import java.util.List;

public record AssetType(AssetTypeId id, String name, List<String> attributes) {

    public AssetType {
        attributes = List.copyOf(attributes);
    }
}
