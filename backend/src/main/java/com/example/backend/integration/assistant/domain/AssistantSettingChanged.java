package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.identity.domain.User;

public record AssistantSettingChanged(User actor, boolean enabled) {}
