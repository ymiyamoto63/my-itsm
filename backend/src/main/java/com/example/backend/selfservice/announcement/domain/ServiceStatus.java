package com.example.backend.selfservice.announcement.domain;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.List;

public record ServiceStatus(ItServiceKey key, String name, List<Announcement> current, List<Announcement> upcoming) {

    public ServiceStatus {
        current = List.copyOf(current);
        upcoming = List.copyOf(upcoming);
    }

    public ServiceCondition condition() {
        return ServiceCondition.of(current);
    }
}
