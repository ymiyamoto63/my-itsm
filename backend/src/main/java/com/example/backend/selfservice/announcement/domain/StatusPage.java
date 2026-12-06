package com.example.backend.selfservice.announcement.domain;

import java.util.List;

public record StatusPage(List<Announcement> general, List<ServiceStatus> services) {

    public StatusPage {
        general = List.copyOf(general);
        services = List.copyOf(services);
    }
}
