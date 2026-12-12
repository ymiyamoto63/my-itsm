package com.example.backend.servicedesk.retention.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;

public record DataPurged(
        User actor,
        List<RequestKey> requests,
        int attachments,
        int serviceFiles,
        List<String> endedCompanies,
        int assets,
        int anonymizedCustomers) {

    public DataPurged {
        requests = List.copyOf(requests);
        endedCompanies = List.copyOf(endedCompanies);
    }

    public boolean isEmpty() {
        return requests.isEmpty() && attachments == 0 && serviceFiles == 0 && endedCompanies.isEmpty();
    }
}
