package com.example.backend.servicedesk.request.domain;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CustomerRequestPage(List<ServiceRequest> requests, Counts counts) {

    public record Counts(int mine, int organization, int all, int open, int done, Map<UUID, Integer> groups) {

        public Counts {
            groups = Map.copyOf(groups);
        }
    }

    public CustomerRequestPage {
        requests = List.copyOf(requests);
    }
}
