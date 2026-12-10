package com.example.backend.configuration.asset.domain;

import com.example.backend.platform.organization.domain.CustomerScopeId;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

public record AssetName(AssetTypeId type, @Nullable CustomerScopeId customer, String name) {

    public AssetName {
        name = name.strip().toLowerCase(Locale.ROOT);
    }
}
