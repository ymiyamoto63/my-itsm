package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.PendingApproval;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class StuckApprovals {

    private final ItServiceReach reach;

    public StuckApprovals(ItServiceReach reach) {
        this.reach = reach;
    }

    @Transactional(readOnly = true)
    public Set<RequestKey> among(Collection<ServiceRequest> requests) {
        Map<ItServiceKey, List<ServiceRequest>> waiting = requests.stream()
                .filter(request -> request.approval() != null)
                .collect(Collectors.groupingBy(request -> request.key().itService()));
        Set<RequestKey> stuck = new HashSet<>();
        waiting.forEach((itService, inService) -> {
            Set<UserId> candidates = inService.stream()
                    .map(ServiceRequest::approval)
                    .filter(Objects::nonNull)
                    .flatMap(approval -> approval.stillToDecide().stream())
                    .collect(Collectors.toUnmodifiableSet());
            Set<UserId> mayApprove = reach.approversAmong(itService, candidates);
            for (ServiceRequest request : inService) {
                PendingApproval approval = request.approval();
                if (approval != null && approval.stuck(mayApprove)) {
                    stuck.add(request.key());
                }
            }
        });
        return Set.copyOf(stuck);
    }
}
