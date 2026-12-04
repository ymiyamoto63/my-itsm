package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetType;
import com.example.backend.configuration.asset.domain.AssetTypeDraft;
import com.example.backend.configuration.asset.domain.AssetTypeId;
import java.util.List;
import java.util.Optional;

public interface AssetTypes {

    List<AssetType> findAll();

    Optional<AssetType> findById(AssetTypeId id);

    AssetType insert(AssetTypeDraft draft);

    void update(AssetTypeId id, AssetTypeDraft draft);

    void delete(AssetTypeId id);
}
