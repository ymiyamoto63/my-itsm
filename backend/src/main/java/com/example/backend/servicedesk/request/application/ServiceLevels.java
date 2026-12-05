package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ServiceLevels {

    public static final int MAX_REQUESTS = 200;

    private final ServiceRequests requests;
    private final SlaClocks meter;
    private final AgentScope scope;

    public ServiceLevels(ServiceRequests requests, SlaClocks meter, AgentScope scope) {
        this.requests = requests;
        this.meter = meter;
        this.scope = scope;
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public Map<RequestKey, List<SlaClock>> measure(User viewer, List<RequestKey> keys) {
        if (keys.size() > MAX_REQUESTS) {
            throw new InvalidInputException("SLAs can be measured for at most " + MAX_REQUESTS + " requests at once");
        }
        Set<ItServiceKey> closed = scope.closedTo(viewer);
        return meter.measure(requests.findByKeys(keys).stream()
                .filter(request -> !closed.contains(request.key().itService()))
                .toList());
    }
}
