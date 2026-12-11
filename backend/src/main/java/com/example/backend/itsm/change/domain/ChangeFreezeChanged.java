package com.example.backend.itsm.change.domain;

import com.example.backend.platform.identity.domain.User;

public record ChangeFreezeChanged(User actor, ChangeFreeze freeze, boolean added) {}
