package com.example.backend.configuration.asset.domain;

import com.example.backend.platform.identity.domain.UserId;

public record AssetOwner(UserId id, String displayName, String email) {}
