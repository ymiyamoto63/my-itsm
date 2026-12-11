package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.ApiTokenScope;

public record ApiTokenSignedIn(SignedInUser user, ApiTokenScope scope) {}
