package com.example.backend.request.application;

import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.QueueFilter;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.request.domain.SlaClock;
import com.example.backend.request.domain.SlaCondition;
import com.example.backend.request.domain.StatusId;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestDesk {

    public static final int QUEUE_LIMIT = ServiceLevels.MAX_REQUESTS;

    private final ServiceRequests requests;
    private final RequestChanges changes;
    private final SlaMeter meter;

    public RequestDesk(ServiceRequests requests, RequestChanges changes, SlaMeter meter) {
        this.requests = requests;
        this.changes = changes;
        this.meter = meter;
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> queue(User viewer, QueueFilter filter) {
        List<ServiceRequest> found = requests.findQueue(filter, viewer.id());
        if (filter.sla() != SlaCondition.ANY) {
            Map<RequestKey, List<SlaClock>> clocks = meter.measure(found);
            found = found.stream()
                    .filter(request -> filter.sla().matches(clocks.getOrDefault(request.key(), List.of())))
                    .toList();
        }
        return found.stream().limit(QUEUE_LIMIT).toList();
    }

    @Transactional
    public ServiceRequest changeStatus(User actor, RequestKey key, StatusId to) {
        changes.moveTo(key, Actor.of(actor), to);
        return changes.get(key);
    }

    @Transactional
    public ServiceRequest assign(User actor, RequestKey key, @Nullable UserId assigneeId) {
        changes.assign(key, Actor.of(actor), assigneeId);
        return changes.get(key);
    }

    @Transactional
    public ServiceRequest changePriority(User actor, RequestKey key, Priority priority) {
        changes.changePriority(key, Actor.of(actor), priority);
        return changes.get(key);
    }

    @Transactional
    public ServiceRequest linkProblem(User actor, RequestKey key, @Nullable RequestKey problem) {
        changes.linkProblem(key, Actor.of(actor), problem);
        return changes.get(key);
    }

    @Transactional(readOnly = true)
    public List<ServiceRequest> incidents(RequestKey problem) {
        return requests.findIncidentsOf(changes.get(problem).id());
    }

    @Transactional
    public Activity comment(User actor, RequestKey key, String body, boolean internal) {
        return changes.comment(key, Actor.of(actor), body, internal);
    }
}
