package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.application.StuckApprovals;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class RequestResponses {

    private final StuckApprovals stuckApprovals;

    RequestResponses(StuckApprovals stuckApprovals) {
        this.stuckApprovals = stuckApprovals;
    }

    RequestResponse of(ServiceRequest request, User viewer) {
        return list(List.of(request), viewer).getFirst();
    }

    List<RequestResponse> list(List<ServiceRequest> requests, User viewer) {
        Set<RequestKey> stuck = viewer.role().isStaff() ? stuckApprovals.among(requests) : Set.of();
        return requests.stream()
                .map(request -> RequestResponse.of(request, viewer, stuck.contains(request.key())))
                .toList();
    }
}
