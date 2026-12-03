package com.example.backend.asset.application;

import com.example.backend.asset.domain.AssetId;
import com.example.backend.asset.domain.AssetRelation;
import com.example.backend.asset.domain.AssetRelationId;
import com.example.backend.asset.domain.AssetRelationKind;
import java.util.List;

public interface AssetRelations {

    List<AssetRelation> findAround(AssetId asset);

    int countAround(AssetId asset);

    AssetRelationId insert(AssetId from, AssetId to, AssetRelationKind kind);

    boolean delete(AssetId asset, AssetRelationId id);
}
