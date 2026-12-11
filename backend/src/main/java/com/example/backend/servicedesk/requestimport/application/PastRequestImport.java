package com.example.backend.servicedesk.requestimport.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.FieldValue;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.workflow.application.ItServiceWorkflows;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.Workflow;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.ImportedOrigin;
import com.example.backend.servicedesk.request.domain.PastRequest;
import com.example.backend.servicedesk.requestimport.domain.PastDateTime;
import com.example.backend.servicedesk.requestimport.domain.PastRequestImportProblem;
import com.example.backend.servicedesk.requestimport.domain.PastRequestImportResult;
import com.example.backend.servicedesk.requestimport.domain.PastRequestRow;
import com.example.backend.servicedesk.requestimport.domain.PastRequestRowProblem;
import com.example.backend.servicedesk.requestimport.domain.PastRequestsImported;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class PastRequestImport {

    public static final int MAX_ROWS = 10_000;

    private final ItServiceAdministration administration;
    private final ItServiceWorkflows workflows;
    private final ServiceRequests requests;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public PastRequestImport(
            ItServiceAdministration administration,
            ItServiceWorkflows workflows,
            ServiceRequests requests,
            ApplicationEventPublisher events,
            Clock clock) {
        this.administration = administration;
        this.workflows = workflows;
        this.requests = requests;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PastRequestImportResult check(ItServiceKey key, List<PastRequestRow> rows, ZoneId zone) {
        return planOf(key, rows, zone).result(false);
    }

    @Transactional
    public PastRequestImportResult apply(ItServiceKey key, List<PastRequestRow> rows, ZoneId zone, User actor) {
        Plan plan = planOf(key, rows, zone);
        if (!plan.problems().isEmpty() || plan.requests().isEmpty()) {
            return plan.result(false);
        }
        requests.importPast(
                plan.itService(),
                plan.initial(),
                plan.closed(),
                plan.requests().stream()
                        .sorted(Comparator.comparing(PastRequest::createdAt))
                        .toList());
        events.publishEvent(new PastRequestsImported(actor, key, plan.requests().size()));
        return plan.result(true);
    }

    private Plan planOf(ItServiceKey key, List<PastRequestRow> rows, ZoneId zone) {
        if (rows.size() > MAX_ROWS) {
            throw new InvalidInputException("an import has at most " + MAX_ROWS + " rows");
        }
        ItService itService = administration.getItService(key);
        Workflow workflow = workflows.find(key);
        WorkflowStatus closed = workflow.statuses().stream()
                .filter(status -> status.category() == StatusCategory.CLOSED)
                .findFirst()
                .orElseThrow(() -> new ConflictException(key.value() + " has no closed status"));
        Map<RequestTypeId, RequestType> types = administration.listRequestTypes(key).stream()
                .collect(Collectors.toMap(RequestType::id, Function.identity()));
        Plan plan = new Plan(
                itService,
                workflow.initialStatus(),
                closed,
                rows.size(),
                requests.findImportedKeys(itService.id()),
                new HashSet<>(),
                new ArrayList<>(),
                new ArrayList<>());
        Instant now = clock.instant();
        for (int index = 0; index < rows.size(); index++) {
            PastRequestRow row = rows.get(index);
            RequestTypeId typeId = row.requestType();
            RequestType type = typeId == null ? null : types.get(typeId);
            if (typeId != null && type == null) {
                throw new InvalidInputException("no request type " + typeId.value() + " in " + key.value());
            }
            PastRequestImportProblem problem = plan(row, type, zone, now, plan);
            if (problem != null) {
                plan.problems().add(new PastRequestRowProblem(index + 1, problem));
            }
        }
        return plan;
    }

    private static @Nullable PastRequestImportProblem plan(
            PastRequestRow row, @Nullable RequestType type, ZoneId zone, Instant now, Plan plan) {
        String originalKey = row.originalKey().strip();
        String summary = row.summary().strip();
        if (originalKey.isEmpty()) {
            return PastRequestImportProblem.ORIGINAL_KEY_MISSING;
        }
        if (originalKey.length() > ImportedOrigin.KEY_LIMIT) {
            return PastRequestImportProblem.ORIGINAL_KEY_TOO_LONG;
        }
        if (plan.imported().contains(originalKey)) {
            return PastRequestImportProblem.ORIGINAL_KEY_IMPORTED;
        }
        if (!plan.seen().add(originalKey)) {
            return PastRequestImportProblem.ORIGINAL_KEY_REPEATED;
        }
        if (summary.isEmpty()) {
            return PastRequestImportProblem.SUMMARY_MISSING;
        }
        if (summary.length() > FieldValue.SHORT_TEXT_LIMIT) {
            return PastRequestImportProblem.SUMMARY_TOO_LONG;
        }
        if (row.details().length() > FieldValue.LONG_TEXT_LIMIT) {
            return PastRequestImportProblem.DETAILS_TOO_LONG;
        }
        if (row.createdAt().isBlank()) {
            return PastRequestImportProblem.CREATED_AT_MISSING;
        }
        Optional<Instant> createdAt = PastDateTime.parse(row.createdAt(), zone);
        if (createdAt.isEmpty()) {
            return PastRequestImportProblem.CREATED_AT_INVALID;
        }
        if (createdAt.get().isAfter(now)) {
            return PastRequestImportProblem.CREATED_AT_IN_FUTURE;
        }
        Optional<Instant> closedAt = row.closedAt().isBlank() ? createdAt : PastDateTime.parse(row.closedAt(), zone);
        if (closedAt.isEmpty()) {
            return PastRequestImportProblem.CLOSED_AT_INVALID;
        }
        if (closedAt.get().isAfter(now)) {
            return PastRequestImportProblem.CLOSED_AT_IN_FUTURE;
        }
        if (closedAt.get().isBefore(createdAt.get())) {
            return PastRequestImportProblem.CLOSED_BEFORE_CREATED;
        }
        String reporter = row.originalReporter().strip();
        String customer = row.originalCustomer().strip();
        String assignee = row.originalAssignee().strip();
        if (reporter.length() > ImportedOrigin.NAME_LIMIT) {
            return PastRequestImportProblem.ORIGINAL_REPORTER_TOO_LONG;
        }
        if (customer.length() > ImportedOrigin.NAME_LIMIT) {
            return PastRequestImportProblem.ORIGINAL_CUSTOMER_TOO_LONG;
        }
        if (assignee.length() > ImportedOrigin.NAME_LIMIT) {
            return PastRequestImportProblem.ORIGINAL_ASSIGNEE_TOO_LONG;
        }
        String log = row.log().strip();
        if (log.length() > FieldValue.LONG_TEXT_LIMIT) {
            return PastRequestImportProblem.LOG_TOO_LONG;
        }
        plan.requests()
                .add(new PastRequest(
                        new ImportedOrigin(originalKey, orNull(reporter), orNull(customer), orNull(assignee)),
                        type,
                        row.priority(),
                        summary,
                        row.details().strip(),
                        createdAt.get(),
                        closedAt.get(),
                        log));
        return null;
    }

    private static @Nullable String orNull(String text) {
        return text.isEmpty() ? null : text;
    }

    private record Plan(
            ItService itService,
            WorkflowStatus initial,
            WorkflowStatus closed,
            int rows,
            Set<String> imported,
            Set<String> seen,
            List<PastRequest> requests,
            List<PastRequestRowProblem> problems) {

        PastRequestImportResult result(boolean done) {
            return new PastRequestImportResult(rows, done, problems);
        }
    }
}
