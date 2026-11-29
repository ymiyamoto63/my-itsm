package com.example.backend.asset.domain;

import com.example.backend.identity.domain.UserId;

public record AssetOwner(UserId id, String displayName, String email) {}
