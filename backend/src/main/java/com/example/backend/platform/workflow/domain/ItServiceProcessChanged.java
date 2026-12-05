package com.example.backend.platform.workflow.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record ItServiceProcessChanged(
        User actor, ItServiceKey itService, @Nullable String requestType, Part part, List<SettingChange> changes) {

    public enum Part {
        WORKFLOW,
        SLA_GOALS
    }
}
