package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetType;
import com.example.backend.asset.domain.AssetTypeDraft;
import com.example.backend.asset.domain.AssetTypeId;
import java.util.List;
import java.util.Optional;

public interface AssetTypes {

    List<AssetType> findAll();

    Optional<AssetType> findById(AssetTypeId id);

    AssetType insert(AssetTypeDraft draft);

    boolean update(AssetTypeId id, AssetTypeDraft draft);

    boolean delete(AssetTypeId id);
}
