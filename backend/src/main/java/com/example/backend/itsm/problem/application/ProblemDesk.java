package com.example.backend.itsm.problem.application;

import com.example.backend.itsm.problem.domain.KnownError;
import com.example.backend.itsm.problem.domain.ProblemRecord;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.servicedesk.link.application.RequestLinks;
import com.example.backend.servicedesk.link.domain.LinkKind;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class ProblemDesk {

    public static final int KNOWN_ERROR_LIMIT = 50;

    private final RequestChanges changes;
    private final ServiceRequests requests;
    private final ProblemRecords records;
    private final RequestLinks links;
    private final AgentScope scope;

    public ProblemDesk(
            RequestChanges changes,
            ServiceRequests requests,
            ProblemRecords records,
            RequestLinks links,
            AgentScope scope) {
        this.changes = changes;
        this.requests = requests;
        this.records = records;
        this.links = links;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public ProblemRecord recordOf(RequestKey key) {
        return records.find(problem(key).id()).orElse(ProblemRecord.BLANK);
    }

    @Transactional
    public ProblemRecord record(RequestKey key, ProblemRecord record) {
        ServiceRequest problem = problem(key);
        changes.requireEditable(problem);
        records.save(problem.id(), record);
        return record;
    }

    @Transactional(readOnly = true)
    public List<KnownError> knownErrors(User viewer, SearchTerms search) {
        Map<RequestKey, ProblemRecord> found =
                records.findKnownErrors(scope.closedTo(viewer), search, KNOWN_ERROR_LIMIT);
        Map<RequestKey, ServiceRequest> problems = byKey(List.copyOf(found.keySet()));
        Map<RequestKey, RequestKey> fixes = links.targetsOf(
                problems.values().stream().map(ServiceRequest::id).toList(), LinkKind.FIXED_BY);
        Map<RequestKey, ServiceRequest> fixChanges = byKey(List.copyOf(fixes.values()));
        return found.entrySet().stream()
                .flatMap(entry -> Stream.ofNullable(problems.get(entry.getKey()))
                        .map(problem ->
                                new KnownError(problem, entry.getValue(), fixChangeOf(problem, fixes, fixChanges))))
                .toList();
    }

    private static @Nullable ServiceRequest fixChangeOf(
            ServiceRequest problem, Map<RequestKey, RequestKey> fixes, Map<RequestKey, ServiceRequest> changes) {
        RequestKey fix = fixes.get(problem.key());
        return fix == null ? null : changes.get(fix);
    }

    private Map<RequestKey, ServiceRequest> byKey(List<RequestKey> keys) {
        return requests.findByKeys(keys).stream().collect(Collectors.toMap(ServiceRequest::key, Function.identity()));
    }

    private ServiceRequest problem(RequestKey key) {
        ServiceRequest request = changes.get(key);
        if (request.workCategory() != WorkCategory.PROBLEM) {
            throw new NotFoundException(key.value() + " is not a problem");
        }
        return request;
    }
}
