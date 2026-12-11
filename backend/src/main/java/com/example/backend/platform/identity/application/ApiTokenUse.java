package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.ApiTokenScope;
import com.example.backend.platform.identity.domain.UserId;

public record ApiTokenUse(UserId user, ApiTokenScope scope) {}
