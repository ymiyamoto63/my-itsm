package com.example.backend.servicedesk.retention.domain;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;

public record DataPurged(User actor, List<RequestKey> requests, int attachments, int serviceFiles) {

    public DataPurged {
        requests = List.copyOf(requests);
    }
}
