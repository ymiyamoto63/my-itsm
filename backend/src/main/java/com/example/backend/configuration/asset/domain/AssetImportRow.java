package com.example.backend.configuration.asset.domain;

import java.util.Map;

public record AssetImportRow(
        String type, String name, String owner, String company, String organization, Map<String, String> attributes) {

    public AssetImportRow {
        attributes = Map.copyOf(attributes);
    }
}
