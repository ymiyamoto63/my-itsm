package com.example.backend.itsm.problem.application;

import com.example.backend.itsm.problem.domain.KnownError;
import com.example.backend.itsm.problem.domain.ProblemRecord;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.AgentScope;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    private final AgentScope scope;

    public ProblemDesk(RequestChanges changes, ServiceRequests requests, ProblemRecords records, AgentScope scope) {
        this.changes = changes;
        this.requests = requests;
        this.records = records;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public ProblemRecord recordOf(RequestKey key) {
        return records.find(problem(key).id()).orElse(ProblemRecord.BLANK);
    }

    @Transactional
    public ProblemRecord record(RequestKey key, ProblemRecord record) {
        ServiceRequest problem = problem(key);
        records.save(problem.id(), record, fixChangeOf(problem, record.fixChange()));
        return record;
    }

    @Transactional(readOnly = true)
    public List<KnownError> knownErrors(User viewer, SearchTerms search) {
        Map<RequestKey, ProblemRecord> found =
                records.findKnownErrors(scope.closedTo(viewer), search, KNOWN_ERROR_LIMIT);
        List<RequestKey> keys = Stream.concat(
                        found.keySet().stream(),
                        found.values().stream().map(ProblemRecord::fixChange).filter(Objects::nonNull))
                .distinct()
                .toList();
        Map<RequestKey, ServiceRequest> byKey =
                requests.findByKeys(keys).stream().collect(Collectors.toMap(ServiceRequest::key, Function.identity()));
        return found.entrySet().stream()
                .flatMap(entry -> Stream.ofNullable(byKey.get(entry.getKey()))
                        .map(problem -> new KnownError(problem, entry.getValue(), fixChange(byKey, entry.getValue()))))
                .toList();
    }

    private static @Nullable ServiceRequest fixChange(Map<RequestKey, ServiceRequest> byKey, ProblemRecord record) {
        RequestKey change = record.fixChange();
        return change == null ? null : byKey.get(change);
    }

    private @Nullable RequestId fixChangeOf(ServiceRequest problem, @Nullable RequestKey key) {
        if (key == null) {
            return null;
        }
        ServiceRequest change = requests.findByKeys(List.of(key)).stream()
                .filter(found -> found.workCategory() == WorkCategory.CHANGE)
                .filter(found -> found.key().supportDesk().equals(problem.key().supportDesk()))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException(key.value() + " is not a change in "
                        + problem.key().supportDesk().value()));
        return change.id();
    }

    private ServiceRequest problem(RequestKey key) {
        ServiceRequest request = changes.get(key);
        if (request.workCategory() != WorkCategory.PROBLEM) {
            throw new NotFoundException(key.value() + " is not a problem");
        }
        return request;
    }
}
