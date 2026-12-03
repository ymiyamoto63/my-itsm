package com.example.backend.asset.domain;

public record AssetRelation(AssetRelationId id, AssetRelationKind kind, AssetRef from, AssetRef to) {}
