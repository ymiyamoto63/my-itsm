package com.example.backend.configuration.asset.application;

import com.example.backend.configuration.asset.domain.AssetId;
import com.example.backend.configuration.asset.domain.AssetRelation;
import com.example.backend.configuration.asset.domain.AssetRelationId;
import com.example.backend.configuration.asset.domain.AssetRelationKind;
import java.util.List;

public interface AssetRelations {

    List<AssetRelation> findAround(AssetId asset);

    int countAround(AssetId asset);

    AssetRelationId insert(AssetId from, AssetId to, AssetRelationKind kind);

    void delete(AssetRelationId id);
}
