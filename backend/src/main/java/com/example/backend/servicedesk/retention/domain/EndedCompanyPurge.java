package com.example.backend.servicedesk.retention.domain;

import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;

public record EndedCompanyPurge(String company, List<RequestKey> requests, int assets, int anonymizedCustomers) {

    public EndedCompanyPurge {
        requests = List.copyOf(requests);
    }

    public boolean removedAnything() {
        return total() > 0;
    }

    public int total() {
        return requests.size() + assets + anonymizedCustomers;
    }
}
