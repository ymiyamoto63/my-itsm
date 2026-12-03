package com.example.backend.majorincident.domain;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.RequestKey;
import java.util.List;
import java.util.Set;

public record MajorIncidentDeclared(
        RequestKey request, String summary, String declaredBy, List<String> services, Set<UserId> recipients) {

    public MajorIncidentDeclared {
        services = List.copyOf(services);
        recipients = Set.copyOf(recipients);
    }
}
