package com.example.backend.configuration.contract.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;

public record ContractChanged(User actor, String contract, Kind kind, List<SettingChange> changes) {

    public enum Kind {
        CREATED,
        CHANGED,
        DELETED
    }
}
