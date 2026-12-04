package com.example.backend.configuration.asset.domain;

public record AssetRelation(AssetRelationId id, AssetRelationKind kind, AssetRef from, AssetRef to) {}
