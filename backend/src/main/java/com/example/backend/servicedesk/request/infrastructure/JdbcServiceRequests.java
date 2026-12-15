package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.configuration.contract.domain.ContractId;
import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.FieldKind;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.organization.domain.CustomerScope;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusId;
import com.example.backend.platform.workflow.domain.WorkflowStatus;
import com.example.backend.servicedesk.delegation.domain.ApprovalDelegation;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.domain.Answer;
import com.example.backend.servicedesk.request.domain.CustomerRequestFilter;
import com.example.backend.servicedesk.request.domain.CustomerRequestPage;
import com.example.backend.servicedesk.request.domain.DayCount;
import com.example.backend.servicedesk.request.domain.ImportedOrigin;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.LabelPrefix;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.PastRequest;
import com.example.backend.servicedesk.request.domain.PendingApproval;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.QueueFilter;
import com.example.backend.servicedesk.request.domain.QueueOrder;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JdbcServiceRequests implements ServiceRequests {

    private static final String SELECT = ApproverScope.within("""
            SELECT r.id, p.key AS service_key, r.number, r.request_type_id, r.request_type_name, r.work_category,
                   r.summary, r.details, r.answers, r.priority,
                   r.status_id, status.name AS status_name, status.category AS status_category,
                   (SELECT COALESCE(json_agg(json_build_object(
                               'id', next.id, 'name', next.name, 'category', next.category)
                               ORDER BY next.position), '[]')
                    FROM workflow_transitions t
                    JOIN workflow_statuses next ON next.id = t.to_status_id
                    WHERE t.from_status_id = r.status_id AND r.original_key IS NULL) AS next_statuses,
                   r.reporter_id, reporter.display_name AS reporter_name,
                   (SELECT COALESCE(json_agg(json_build_object('id', o.id, 'name', o.name)
                               ORDER BY lower(o.name), o.id), '[]')
                    FROM organization_members m
                    JOIN organizations o ON o.id = m.organization_id
                    WHERE m.user_id = r.reporter_id) AS reporter_organizations,
                   r.assignee_id, assignee.display_name AS assignee_name,
                   r.team_id, team.name AS team_name,
                   r.shared_with, shared.name AS shared_with_name,
                   r.shared_with_company, shared_company.name AS shared_with_company_name,
                   (SELECT COALESCE(json_agg(json_build_object('id', pu.id, 'displayName', pu.display_name)
                               ORDER BY rp.added_at, pu.id), '[]')
                    FROM request_participants rp
                    JOIN users pu ON pu.id = rp.user_id
                    WHERE rp.request_id = r.id
                      AND EXISTS (
                          SELECT 1 FROM organization_members pm
                          JOIN organizations po ON po.id = pm.organization_id
                          JOIN organizations ro ON ro.company_id = po.company_id
                          JOIN organization_members rm ON rm.organization_id = ro.id
                          WHERE pm.user_id = rp.user_id AND rm.user_id = r.reporter_id)) AS participants,
                   (SELECT json_build_object(
                               'approvers', (SELECT COALESCE(json_agg(json_build_object(
                                                     'id', approver.id, 'displayName', approver.display_name)
                                                     ORDER BY approver.display_name, approver.id), '[]')
                                             FROM request_approval_approvers ap
                                             JOIN users approver ON approver.id = ap.user_id
                                             WHERE ap.approval_id = a.id AND MAY_DECIDE(ap)),
                               'approvedBy', (SELECT COALESCE(json_agg(json_build_object(
                                                     'id', approver.id, 'displayName', approver.display_name)
                                                     ORDER BY ap.approved_at, approver.id), '[]')
                                              FROM request_approval_approvers ap
                                              JOIN users approver ON approver.id = ap.user_id
                                              WHERE ap.approval_id = a.id AND ap.approved_at IS NOT NULL
                                                AND MAY_DECIDE(ap)),
                               'voters', (SELECT COALESCE(json_agg(ap.decided_by), '[]')
                                          FROM request_approval_approvers ap
                                          WHERE ap.approval_id = a.id AND ap.decided_by IS NOT NULL
                                            AND MAY_DECIDE(ap)),
                               'delegations', (SELECT COALESCE(json_agg(json_build_object(
                                                     'delegator', d.user_id, 'id', delegate.id,
                                                     'displayName', delegate.display_name)
                                                     ORDER BY delegate.display_name, delegate.id), '[]')
                                               FROM request_approval_approvers ap
                                               JOIN approval_delegations d ON d.user_id = ap.user_id
                                               JOIN users delegate ON delegate.id = d.delegate_id
                                               WHERE ap.approval_id = a.id AND delegate.role <> 'CUSTOMER'
                                                 AND delegate.deactivated_at IS NULL
                                                 AND MAY_DECIDE(ap)),
                               'needed', LEAST(a.approvals_needed, (
                                   SELECT count(*) FROM request_approval_approvers ap
                                   WHERE ap.approval_id = a.id AND MAY_DECIDE(ap))),
                               'approved', json_build_object(
                                   'id', approved.id, 'name', approved.name, 'category', approved.category),
                               'declined', json_build_object(
                                   'id', declined.id, 'name', declined.name, 'category', declined.category))
                    FROM request_approvals a
                    JOIN workflow_statuses approved ON approved.id = a.approved_status_id
                    JOIN workflow_statuses declined ON declined.id = a.declined_status_id
                    WHERE a.request_id = r.id AND a.status_id = r.status_id) AS approval,
                   (SELECT COALESCE(string_agg(rl.label, ' '), '')
                    FROM request_labels rl WHERE rl.request_id = r.id) AS labels,
                   r.created_at, r.updated_at,
                   r.original_key, r.original_reporter, r.original_customer, r.original_assignee
            FROM service_requests r
            JOIN services p ON p.id = r.service_id
            JOIN workflow_statuses status ON status.id = r.status_id
            JOIN users reporter ON reporter.id = r.reporter_id
            LEFT JOIN users assignee ON assignee.id = r.assignee_id
            LEFT JOIN teams team ON team.id = r.team_id
            LEFT JOIN organizations shared ON shared.id = r.shared_with
            LEFT JOIN customer_companies shared_company ON shared_company.id = r.shared_with_company
            """);

    private static final String SEEN_BY_CUSTOMER = """
            WITH involved AS (
                SELECT id FROM service_requests WHERE reporter_id = :customer
                UNION
                SELECT rp.request_id FROM request_participants rp
                JOIN service_requests s ON s.id = rp.request_id
                WHERE rp.user_id = :customer
                  AND EXISTS (
                      SELECT 1 FROM organization_members pm
                      JOIN organizations po ON po.id = pm.organization_id
                      JOIN organizations ro ON ro.company_id = po.company_id
                      JOIN organization_members rm ON rm.organization_id = ro.id
                      WHERE pm.user_id = rp.user_id AND rm.user_id = s.reporter_id)
            ), sharing AS (
                SELECT s.id, s.shared_with AS party FROM service_requests s
                JOIN organization_members m ON m.organization_id = s.shared_with
                WHERE m.user_id = :customer
                UNION
                SELECT s.id, s.shared_with_company FROM service_requests s
                JOIN organizations o ON o.company_id = s.shared_with_company
                JOIN organization_members m ON m.organization_id = o.id
                WHERE m.user_id = :customer
            )
            """;

    private static final String NEWEST_FIRST = " ORDER BY r.updated_at DESC, r.id DESC";
    private static final String PRIORITY_RANK = Arrays.stream(Priority.values())
            .map(Enum::name)
            .collect(Collectors.joining("', '", "array_position(ARRAY['", "'], r.priority)"));

    private static final String FIRST_REPORTER_ORGANIZATION = """
            (SELECT min(lower(o.name)) FROM organization_members m
             JOIN organizations o ON o.id = m.organization_id
             WHERE m.user_id = r.reporter_id)""";

    private static final TypeReference<List<AnswerRow>> ANSWER_ROWS = new TypeReference<>() {};

    private static final TypeReference<List<StatusRow>> STATUS_ROWS = new TypeReference<>() {};

    private static final TypeReference<List<ApproverRow>> PARTICIPANT_ROWS = new TypeReference<>() {};

    private static final TypeReference<List<OrganizationRow>> ORGANIZATION_ROWS = new TypeReference<>() {};

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    JdbcServiceRequests(JdbcClient jdbc, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    private record AnswerRow(
            UUID fieldId, String label, @Nullable FieldKind kind, String value) {}

    private record StatusRow(UUID id, String name, StatusCategory category) {}

    private record ApproverRow(UUID id, String displayName) {}

    private record OrganizationRow(UUID id, String name) {}

    private record DelegationRow(UUID delegator, UUID id, String displayName) {}

    private record ApprovalRow(
            List<ApproverRow> approvers,
            List<ApproverRow> approvedBy,
            List<UUID> voters,
            List<DelegationRow> delegations,
            int needed,
            StatusRow approved,
            StatusRow declined) {}

    @Override
    public ServiceRequest open(
            ItService itService,
            RequestType type,
            RequestContent content,
            UserId reporter,
            @Nullable CustomerScope sharedWith) {
        UUID id = jdbc.sql("""
                        WITH allocated AS (
                            UPDATE services SET request_counter = request_counter + 1
                            WHERE id = :itService
                            RETURNING request_counter
                        )
                        INSERT INTO service_requests
                            (service_id, number, request_type_id, request_type_name, work_category,
                             summary, details, answers, status_id, reporter_id, shared_with,
                             shared_with_company)
                        SELECT :itService, request_counter, :type, :typeName, :category,
                               :summary, :details, CAST(:answers AS jsonb), initial.id, :reporter, :sharedWith,
                               :sharedWithCompany
                        FROM allocated
                        JOIN workflow_statuses initial ON initial.service_id = :itService AND initial.initial
                        RETURNING id
                        """)
                .param("itService", itService.id().value())
                .param("type", type.id().value())
                .param("typeName", type.name())
                .param("category", type.workCategory().name())
                .param("summary", content.summary())
                .param("details", content.details())
                .param(
                        "answers",
                        json.writeValueAsString(content.answers().stream()
                                .map(answer -> new AnswerRow(
                                        answer.fieldId().value(), answer.label(), answer.kind(), answer.value()))
                                .toList()))
                .param("reporter", reporter.value())
                .param("sharedWith", idOf(sharedWith, CustomerScope.Kind.ORGANIZATION), Types.OTHER)
                .param("sharedWithCompany", idOf(sharedWith, CustomerScope.Kind.COMPANY), Types.OTHER)
                .query(UUID.class)
                .single();
        return jdbc.sql(SELECT + "WHERE r.id = :id")
                .param("id", id)
                .query(this::map)
                .single();
    }

    @Override
    public Optional<ServiceRequest> findByKey(RequestKey key) {
        return jdbc.sql(SELECT + "WHERE p.key = :itService AND r.number = :number")
                .param("itService", key.itService().value())
                .param("number", key.number())
                .query(this::map)
                .optional();
    }

    @Override
    public Optional<ServiceRequest> findById(RequestId id) {
        return jdbc.sql(SELECT + "WHERE r.id = :id")
                .param("id", id.value())
                .query(this::map)
                .optional();
    }

    @Override
    public void lock(Set<RequestId> ids) {
        jdbc.sql("SELECT id FROM service_requests WHERE id = ANY(:ids) ORDER BY id FOR UPDATE")
                .param("ids", ids.stream().map(RequestId::value).toArray(UUID[]::new))
                .query(UUID.class)
                .list();
    }

    @Override
    public Optional<RequestKey> findMovedFrom(RequestKey old) {
        return jdbc.sql("""
                        SELECT current_service.key, r.number
                        FROM request_key_aliases a
                        JOIN services old_service ON old_service.id = a.service_id
                        JOIN service_requests r ON r.id = a.request_id
                        JOIN services current_service ON current_service.id = r.service_id
                        WHERE old_service.key = :itService AND a.number = :number
                        """)
                .param("itService", old.itService().value())
                .param("number", old.number())
                .query((rs, rowNum) -> new RequestKey(new ItServiceKey(rs.getString("key")), rs.getInt("number")))
                .optional();
    }

    @Override
    public ServiceRequest move(RequestId id, ItService to, RequestType type) {
        jdbc.sql("""
                        INSERT INTO request_key_aliases (service_id, number, request_id)
                        SELECT service_id, number, id FROM service_requests WHERE id = :id
                        """).param("id", id.value()).update();
        String category = type.workCategory().name();
        jdbc.sql("""
                        WITH allocated AS (
                            UPDATE services SET request_counter = request_counter + 1
                            WHERE id = :to
                            RETURNING request_counter
                        )
                        UPDATE service_requests r
                        SET service_id = :to, number = allocated.request_counter,
                            request_type_id = :type, request_type_name = :typeName, work_category = :category,
                            status_id = initial.id, assignee_id = NULL, team_id = NULL,
                            contract_id = NULL, plan_id = NULL, updated_at = :now
                        FROM allocated
                        JOIN workflow_statuses initial ON initial.service_id = :to AND initial.initial
                        WHERE r.id = :id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .param("to", to.id().value())
                .param("type", type.id().value())
                .param("typeName", type.name())
                .param("category", category)
                .update();
        jdbc.sql("DELETE FROM request_approvals WHERE request_id = :id")
                .param("id", id.value())
                .update();
        return jdbc.sql(SELECT + "WHERE r.id = :id")
                .param("id", id.value())
                .query(this::map)
                .single();
    }

    @Override
    public List<ServiceRequest> findByKeys(List<RequestKey> keys) {
        return jdbc.sql(SELECT + "WHERE p.key || '-' || r.number = ANY(:keys)" + NEWEST_FIRST)
                .param("keys", keys.stream().map(RequestKey::value).toArray(String[]::new))
                .query(this::map)
                .list();
    }

    @Override
    public List<RequestKey> findOpenWithTeamOfAnotherDepartment(ItServiceKey itService) {
        return jdbc.sql("""
                        SELECT r.number FROM service_requests r
                        JOIN services s ON s.id = r.service_id
                        JOIN teams t ON t.id = r.team_id
                        JOIN workflow_statuses status ON status.id = r.status_id
                        WHERE s.key = :itService AND t.department_id <> s.department_id
                          AND status.category NOT IN ('RESOLVED', 'CLOSED')
                        ORDER BY r.number
                        """)
                .param("itService", itService.value())
                .query((rs, rowNum) -> new RequestKey(itService, rs.getInt("number")))
                .list();
    }

    @Override
    public List<ServiceRequest> findVisibleToCustomer(UserId customer) {
        return jdbc.sql(SEEN_BY_CUSTOMER + SELECT + """
                        WHERE r.id IN (SELECT id FROM involved UNION SELECT id FROM sharing)
                        """ + NEWEST_FIRST)
                .param("customer", customer.value())
                .query(this::map)
                .list();
    }

    @Override
    public CustomerRequestPage findForCustomer(UserId customer, CustomerRequestFilter filter) {
        String facts = SEEN_BY_CUSTOMER + customerFacts(filter.text().terms().size());
        Map<UUID, Integer> groups = customerStatement(facts + """
                        SELECT party, count(*) AS requests FROM facts WHERE party IS NOT NULL GROUP BY party
                        """, customer, filter)
                .query((rs, rowNum) -> Map.entry(rs.getObject("party", UUID.class), rs.getInt("requests")))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        CustomerRequestPage.Counts counts = customerStatement(facts + """
                        SELECT (SELECT count(*) FROM facts WHERE involved) AS mine,
                               (SELECT count(*) FROM facts WHERE party IS NOT NULL) AS organization,
                               count(*) AS every,
                               count(*) FILTER (WHERE ongoing) AS ongoing,
                               count(*) FILTER (WHERE NOT ongoing) AS done
                        FROM chosen
                        """, customer, filter)
                .query((rs, rowNum) -> new CustomerRequestPage.Counts(
                        rs.getInt("mine"),
                        rs.getInt("organization"),
                        rs.getInt("every"),
                        rs.getInt("ongoing"),
                        rs.getInt("done"),
                        groups))
                .single();
        List<ServiceRequest> page = customerStatement(facts + SELECT + """
                        WHERE r.id IN (
                            SELECT id FROM chosen
                            WHERE :progress = 'ALL' OR ongoing = (:progress = 'OPEN')
                            ORDER BY updated_at DESC, id DESC
                            LIMIT :limit)
                        """ + NEWEST_FIRST, customer, filter)
                .param("progress", filter.progress().name())
                .param("limit", filter.limit())
                .query(this::map)
                .list();
        return new CustomerRequestPage(page, counts);
    }

    private JdbcClient.StatementSpec customerStatement(String sql, UserId customer, CustomerRequestFilter filter) {
        JdbcClient.StatementSpec statement = jdbc.sql(sql)
                .param("customer", customer.value())
                .param("view", filter.view().name())
                .param("group", filter.group(), Types.OTHER);
        List<String> terms = filter.text().terms();
        for (int i = 0; i < terms.size(); i++) {
            statement = statement.param("term" + i, "%" + escapeLike(terms.get(i)) + "%");
        }
        return statement;
    }

    private static String customerFacts(int terms) {
        String matchesEveryTerm = IntStream.range(0, terms)
                .mapToObj(term -> """
                         AND (lower(normalize(p.key || '-' || r.number, NFKC))%1$s
                              OR lower(normalize(r.summary, NFKC))%1$s
                              OR lower(normalize(reporter.display_name, NFKC))%1$s
                              OR lower(normalize(r.request_type_name, NFKC))%1$s)
                        """.formatted(" LIKE :term" + term + " ESCAPE '\\'"))
                .collect(Collectors.joining());
        return """
                , facts AS (
                    SELECT r.id, r.updated_at,
                           r.id IN (SELECT id FROM involved) AS involved,
                           sharing.party,
                           status.category NOT IN ('RESOLVED', 'CLOSED') AS ongoing,
                           (TRUE %s) AS matches
                    FROM service_requests r
                    JOIN services p ON p.id = r.service_id
                    JOIN workflow_statuses status ON status.id = r.status_id
                    JOIN users reporter ON reporter.id = r.reporter_id
                    LEFT JOIN sharing ON sharing.id = r.id
                    WHERE r.id IN (SELECT id FROM involved) OR sharing.id IS NOT NULL
                ), chosen AS (
                    SELECT id, updated_at, ongoing FROM facts
                    WHERE matches
                      AND CASE WHEN :view = 'MINE' THEN involved
                               ELSE party IS NOT NULL AND (CAST(:group AS uuid) IS NULL OR party = CAST(:group AS uuid))
                          END
                )
                """.formatted(matchesEveryTerm);
    }

    @Override
    public List<ServiceRequest> findAwaitingApproval(UserId approver) {
        return jdbc.sql(ApproverScope.within(SELECT + """
                        WHERE EXISTS (
                            SELECT 1
                            FROM request_approvals a
                            JOIN request_approval_approvers ap ON ap.approval_id = a.id
                            WHERE a.request_id = r.id AND a.status_id = r.status_id AND ap.approved_at IS NULL
                              AND MAY_DECIDE(ap)
                              AND NOT EXISTS (
                                  SELECT 1 FROM request_approval_approvers voted
                                  WHERE voted.approval_id = a.id AND voted.decided_by = :approver
                                    AND MAY_DECIDE(voted))
                              AND (ap.user_id = :approver OR (
                                  NOT EXISTS (
                                      SELECT 1 FROM request_approval_approvers own
                                      WHERE own.approval_id = a.id AND own.user_id = :approver
                                        AND MAY_DECIDE(own))
                                  AND EXISTS (
                                      SELECT 1 FROM approval_delegations d
                                      JOIN users delegate ON delegate.id = d.delegate_id
                                      WHERE d.user_id = ap.user_id AND d.delegate_id = :approver
                                        AND delegate.role <> 'CUSTOMER' AND delegate.deactivated_at IS NULL))))
                        """ + NEWEST_FIRST))
                .param("approver", approver.value())
                .query(this::map)
                .list();
    }

    @Override
    public List<ServiceRequest> findWithRepliesAwaitingApproval(Set<ItServiceKey> itServices, UserId except) {
        return jdbc.sql(SELECT + """
                        WHERE p.key = ANY(:itServices) AND EXISTS (
                            SELECT 1
                            FROM request_activity a
                            JOIN request_comments c ON c.activity_id = a.id
                            WHERE a.request_id = r.id AND c.reply_review = 'PENDING' AND NOT c.deleted
                              AND a.actor_id <> :except)
                        """ + NEWEST_FIRST)
                .param(
                        "itServices",
                        itServices.stream().map(ItServiceKey::value).toArray(String[]::new))
                .param("except", except.value())
                .query(this::map)
                .list();
    }

    @Override
    public List<ServiceRequest> findQueue(
            QueueFilter filter, UserId viewer, Set<ItServiceKey> closed, @Nullable Integer limit) {
        List<String> terms = filter.text().terms();
        List<String> reporterTerms = filter.reporter().terms();
        String matchesEveryTerm = IntStream.range(0, terms.size())
                .mapToObj(JdbcServiceRequests::matchesTerm)
                .collect(Collectors.joining());
        String reporterMatchesEveryTerm = IntStream.range(0, reporterTerms.size())
                .mapToObj(JdbcServiceRequests::reporterMatchesTerm)
                .collect(Collectors.joining());
        JdbcClient.StatementSpec statement = jdbc.sql(
                        SELECT + """
                        WHERE (cardinality(:itServices) = 0 OR p.key = ANY(:itServices))
                          AND p.key <> ALL(:closed)
                          AND (cardinality(:types) = 0 OR r.request_type_id = ANY(:types))
                          AND (cardinality(:categories) = 0 OR r.work_category = ANY(:categories))
                          AND (cardinality(:statuses) = 0 OR status.category = ANY(:statuses))
                          AND (cardinality(:priorities) = 0 OR r.priority = ANY(:priorities))
                          AND (:anyone
                               OR (:me AND r.assignee_id = :viewer)
                               OR (:unassigned AND r.assignee_id IS NULL)
                               OR r.assignee_id = ANY(:assignees))
                          AND (cardinality(:teams) = 0 OR r.team_id = ANY(:teams))
                          AND (cardinality(:organizations) = 0
                               OR EXISTS (SELECT 1 FROM organization_members om
                                          WHERE om.user_id = r.reporter_id AND om.organization_id = ANY(:organizations)))
                          AND (cardinality(:plans) = 0 OR r.plan_id = ANY(:plans))
                          AND (cardinality(:labels) = 0
                               OR EXISTS (SELECT 1 FROM request_labels l WHERE l.request_id = r.id AND l.label = ANY(:labels)))
                          AND (CAST(:createdWithin AS int) IS NULL
                               OR r.created_at >= :now - make_interval(days => CAST(:createdWithin AS int)))
                          AND (CAST(:notUpdatedFor AS int) IS NULL
                               OR r.updated_at <= :now - make_interval(days => CAST(:notUpdatedFor AS int)))
                        """ + matchesEveryTerm + reporterMatchesEveryTerm + orderBy(filter.order())
                                + " LIMIT CAST(:limit AS int)")
                .param("now", OffsetDateTime.now(clock))
                .param(
                        "itServices",
                        filter.itServices().stream().map(ItServiceKey::value).toArray(String[]::new))
                .param(
                        "types",
                        filter.requestTypes().stream().map(RequestTypeId::value).toArray(UUID[]::new))
                .param(
                        "categories",
                        filter.workCategories().stream().map(WorkCategory::name).toArray(String[]::new))
                .param(
                        "statuses",
                        filter.statuses().stream().map(StatusCategory::name).toArray(String[]::new))
                .param(
                        "priorities",
                        filter.priorities().stream().map(Priority::name).toArray(String[]::new))
                .param("anyone", filter.assignees().isAnyone())
                .param("me", filter.assignees().me())
                .param("unassigned", filter.assignees().unassigned())
                .param(
                        "assignees",
                        filter.assignees().users().stream().map(UserId::value).toArray(UUID[]::new))
                .param("teams", filter.teams().stream().map(TeamId::value).toArray(UUID[]::new))
                .param(
                        "organizations",
                        filter.organizations().stream()
                                .map(OrganizationId::value)
                                .toArray(UUID[]::new))
                .param(
                        "plans",
                        filter.plans().stream().map(ServicePlanId::value).toArray(UUID[]::new))
                .param("labels", filter.labels().stream().map(Label::value).toArray(String[]::new))
                .param("createdWithin", days(filter.createdWithin()), Types.INTEGER)
                .param("notUpdatedFor", days(filter.notUpdatedFor()), Types.INTEGER)
                .param("viewer", viewer.value())
                .param("closed", closed.stream().map(ItServiceKey::value).toArray(String[]::new))
                .param("limit", limit, Types.INTEGER);
        for (int i = 0; i < terms.size(); i++) {
            statement = statement.param("term" + i, "%" + escapeLike(terms.get(i)) + "%");
        }
        for (int i = 0; i < reporterTerms.size(); i++) {
            statement = statement.param("reporter" + i, "%" + escapeLike(reporterTerms.get(i)) + "%");
        }
        return statement.query(this::map).list();
    }

    static String matchesTerm(int term) {
        String like = " LIKE :term" + term + " ESCAPE '\\'";
        return """
                 AND (lower(p.key || '-' || r.number)%1$s
                      OR r.id IN (
                          SELECT s.id FROM service_requests s
                          WHERE request_search_text(s.summary, s.details, s.original_key, s.original_reporter,
                                                    s.original_customer, s.original_assignee)%1$s
                          UNION
                          SELECT a.request_id FROM request_activity a
                          JOIN request_comments c ON c.activity_id = a.id
                          WHERE lower(normalize(c.body, NFKC))%1$s))
                """.formatted(like);
    }

    private static String reporterMatchesTerm(int term) {
        String like = " LIKE :reporter" + term + " ESCAPE '\\'";
        return """
                 AND (lower(normalize(reporter.display_name, NFKC))%1$s
                      OR reporter.email%1$s
                      OR lower(normalize(r.original_reporter, NFKC))%1$s
                      OR lower(normalize(r.original_customer, NFKC))%1$s
                      OR EXISTS (
                          SELECT 1 FROM organization_members m
                          JOIN organizations o ON o.id = m.organization_id
                          WHERE m.user_id = r.reporter_id AND lower(normalize(o.name, NFKC))%1$s))
                """.formatted(like);
    }

    private static @Nullable Integer days(@Nullable DayCount count) {
        return count == null ? null : count.days();
    }

    private static String orderBy(QueueOrder order) {
        return switch (order) {
            case RECENTLY_UPDATED -> NEWEST_FIRST;
            case LEAST_RECENTLY_UPDATED -> " ORDER BY r.updated_at, r.id";
            case NEWEST -> " ORDER BY r.created_at DESC, r.id DESC";
            case OLDEST -> " ORDER BY r.created_at, r.id";
            case PRIORITY -> " ORDER BY " + PRIORITY_RANK + ", r.updated_at DESC, r.id DESC";
            case ORGANIZATION ->
                " ORDER BY " + FIRST_REPORTER_ORGANIZATION + " NULLS LAST, r.updated_at DESC, r.id DESC";
        };
    }

    private static String escapeLike(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @Override
    public boolean changeStatus(RequestId id, StatusId from, StatusId to) {
        return jdbc.sql(
                                "UPDATE service_requests SET status_id = :to, updated_at = :now WHERE id = :id AND status_id = :from")
                        .param("now", OffsetDateTime.now(clock))
                        .param("id", id.value())
                        .param("from", from.value())
                        .param("to", to.value())
                        .update()
                == 1;
    }

    @Override
    public void assign(RequestId id, @Nullable UserId assignee) {
        jdbc.sql("UPDATE service_requests SET assignee_id = :assignee, updated_at = :now WHERE id = :id")
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .param("assignee", assignee == null ? null : assignee.value(), Types.OTHER)
                .update();
    }

    @Override
    public void assignTeam(RequestId id, @Nullable TeamId team) {
        jdbc.sql("UPDATE service_requests SET team_id = :team, updated_at = :now WHERE id = :id")
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .param("team", team == null ? null : team.value(), Types.OTHER)
                .update();
    }

    @Override
    public void share(RequestId id, @Nullable CustomerScope target) {
        jdbc.sql("""
                        UPDATE service_requests
                        SET shared_with = :organization, shared_with_company = :company, updated_at = :now
                        WHERE id = :id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .param("organization", idOf(target, CustomerScope.Kind.ORGANIZATION), Types.OTHER)
                .param("company", idOf(target, CustomerScope.Kind.COMPANY), Types.OTHER)
                .update();
    }

    private static @Nullable UUID idOf(@Nullable CustomerScope target, CustomerScope.Kind kind) {
        return target != null && target.kind() == kind ? target.id() : null;
    }

    @Override
    public Map<UserId, Integer> openCountsByAssignee(Set<UserId> people) {
        return jdbc
                .sql("""
                        SELECT r.assignee_id, count(*) AS open
                        FROM service_requests r JOIN workflow_statuses status ON status.id = r.status_id
                        WHERE r.assignee_id = ANY(:people) AND status.category NOT IN ('RESOLVED', 'CLOSED')
                        GROUP BY r.assignee_id
                        """)
                .param("people", people.stream().map(UserId::value).toArray(UUID[]::new))
                .query((rs, rowNum) ->
                        Map.entry(new UserId(rs.getObject("assignee_id", UUID.class)), rs.getInt("open")))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public void replaceLabels(RequestId id, Labels labels) {
        jdbc.sql("DELETE FROM request_labels WHERE request_id = :id")
                .param("id", id.value())
                .update();
        jdbc.sql("INSERT INTO request_labels (request_id, label) SELECT :id, unnest(:labels)")
                .param("id", id.value())
                .param("labels", labels.values().stream().map(Label::value).toArray(String[]::new))
                .update();
        touch(id);
    }

    @Override
    public List<Label> labelsStartingWith(LabelPrefix prefix, Set<ItServiceKey> hidden, int limit) {
        return jdbc.sql("""
                        SELECT l.label FROM request_labels l
                        JOIN service_requests r ON r.id = l.request_id
                        JOIN services p ON p.id = r.service_id
                        WHERE lower(l.label) LIKE :prefix ESCAPE '\\'
                          AND NOT (p.key = ANY(:hidden))
                        GROUP BY l.label ORDER BY count(*) DESC, l.label LIMIT :limit
                        """)
                .param("prefix", escapeLike(prefix.value()) + "%")
                .param("hidden", hidden.stream().map(ItServiceKey::value).toArray(String[]::new))
                .param("limit", limit)
                .query((rs, rowNum) -> new Label(rs.getString("label")))
                .list();
    }

    @Override
    public void changePriority(RequestId id, Priority priority) {
        jdbc.sql("UPDATE service_requests SET priority = :priority, updated_at = :now WHERE id = :id")
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .param("priority", priority.name())
                .update();
    }

    @Override
    public void touch(RequestId id) {
        jdbc.sql("UPDATE service_requests SET updated_at = :now WHERE id = :id")
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .update();
    }

    @Override
    public void addParticipant(RequestId request, UserId participant) {
        jdbc.sql("""
                        INSERT INTO request_participants (request_id, user_id)
                        VALUES (:request, :user)
                        ON CONFLICT DO NOTHING
                        """)
                .param("request", request.value())
                .param("user", participant.value())
                .update();
    }

    @Override
    public void removeParticipant(RequestId request, UserId participant) {
        jdbc.sql("DELETE FROM request_participants WHERE request_id = :request AND user_id = :user")
                .param("request", request.value())
                .param("user", participant.value())
                .update();
    }

    @Override
    public List<ServiceRequest> findActiveInItServiceBetween(ItServiceKey itService, Instant from, Instant to) {
        return jdbc.sql(SELECT + """
                        WHERE p.key = :itService AND r.created_at < :to AND r.updated_at >= :from
                          AND r.original_key IS NULL
                        ORDER BY r.created_at, r.id
                        """)
                .param("itService", itService.value())
                .param("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                .param("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
                .query(this::map)
                .list();
    }

    @Override
    public List<ServiceRequest> findCreatedUnderContract(ContractId contract, Instant from, Instant to) {
        return jdbc.sql(SELECT + """
                        WHERE r.contract_id = :contract AND r.created_at >= :from AND r.created_at < :to
                        ORDER BY r.created_at, r.id
                        """)
                .param("contract", contract.value())
                .param("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                .param("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC))
                .query(this::map)
                .list();
    }

    @Override
    public Set<String> findImportedKeys(ItServiceId itService) {
        return Set.copyOf(jdbc.sql("""
                        SELECT original_key FROM service_requests
                        WHERE service_id = :itService AND original_key IS NOT NULL
                        """)
                .param("itService", itService.value())
                .query(String.class)
                .list());
    }

    @Override
    public void importPast(ItService itService, WorkflowStatus from, WorkflowStatus closed, List<PastRequest> past) {
        jdbc.sql("""
                        WITH past AS (
                            SELECT * FROM unnest(
                                CAST(:keys AS text[]), CAST(:types AS uuid[]), CAST(:typeNames AS text[]),
                                CAST(:categories AS text[]), CAST(:summaries AS text[]), CAST(:details AS text[]),
                                CAST(:priorities AS text[]), CAST(:createdAt AS timestamptz[]),
                                CAST(:closedAt AS timestamptz[]), CAST(:reporters AS text[]),
                                CAST(:customers AS text[]), CAST(:assignees AS text[]))
                                WITH ORDINALITY AS t(original_key, request_type_id, request_type_name, work_category,
                                                     summary, details, priority, created_at, closed_at,
                                                     original_reporter, original_customer, original_assignee,
                                                     position)
                        ),
                        allocated AS (
                            UPDATE services SET request_counter = request_counter + cardinality(CAST(:keys AS text[]))
                            WHERE id = :itService
                            RETURNING request_counter - cardinality(CAST(:keys AS text[])) AS before
                        )
                        INSERT INTO service_requests
                            (service_id, number, request_type_id, request_type_name, work_category, summary, details,
                             answers, status_id, reporter_id, priority, created_at, updated_at,
                             original_key, original_reporter, original_customer, original_assignee)
                        SELECT :itService, allocated.before + past.position, past.request_type_id,
                               past.request_type_name, past.work_category, past.summary, past.details,
                               '[]', :closed, :reporter, past.priority, past.created_at, past.closed_at,
                               past.original_key, past.original_reporter, past.original_customer,
                               past.original_assignee
                        FROM past CROSS JOIN allocated
                        """)
                .param("itService", itService.id().value())
                .param("closed", closed.id().value())
                .param("reporter", UserId.MIGRATION_ACCOUNT.value())
                .param(
                        "keys",
                        past.stream().map(request -> request.origin().key()).toArray(String[]::new))
                .param(
                        "types",
                        past.stream()
                                .map(request -> request.type() == null
                                        ? null
                                        : request.type().id().value())
                                .toArray(UUID[]::new))
                .param(
                        "typeNames",
                        past.stream()
                                .map(request -> request.type() == null
                                        ? ""
                                        : request.type().name())
                                .toArray(String[]::new))
                .param(
                        "categories",
                        past.stream()
                                .map(request -> (request.type() == null
                                                ? WorkCategory.SERVICE_REQUEST
                                                : request.type().workCategory())
                                        .name())
                                .toArray(String[]::new))
                .param("summaries", past.stream().map(PastRequest::summary).toArray(String[]::new))
                .param("details", past.stream().map(PastRequest::details).toArray(String[]::new))
                .param(
                        "priorities",
                        past.stream().map(request -> request.priority().name()).toArray(String[]::new))
                .param(
                        "createdAt",
                        past.stream()
                                .map(request -> request.createdAt().toString())
                                .toArray(String[]::new))
                .param(
                        "closedAt",
                        past.stream()
                                .map(request -> request.closedAt().toString())
                                .toArray(String[]::new))
                .param(
                        "reporters",
                        past.stream()
                                .map(request -> request.origin().reporter())
                                .toArray(String[]::new))
                .param(
                        "customers",
                        past.stream()
                                .map(request -> request.origin().customer())
                                .toArray(String[]::new))
                .param(
                        "assignees",
                        past.stream()
                                .map(request -> request.origin().assignee())
                                .toArray(String[]::new))
                .update();
        jdbc.sql("""
                        INSERT INTO request_activity
                            (request_id, actor_id, kind, from_value, to_value, from_name, to_name, created_at)
                        SELECT r.id, :reporter, 'STATUS_CHANGED', :fromCategory, :closedCategory, :from, :closed,
                               r.updated_at
                        FROM service_requests r
                        WHERE r.service_id = :itService AND r.original_key = ANY(:keys)
                        """)
                .param("itService", itService.id().value())
                .param("reporter", UserId.MIGRATION_ACCOUNT.value())
                .param("from", from.name())
                .param("closed", closed.name())
                .param("fromCategory", from.category().name())
                .param("closedCategory", closed.category().name())
                .param(
                        "keys",
                        past.stream().map(request -> request.origin().key()).toArray(String[]::new))
                .update();
        List<PastRequest> logged =
                past.stream().filter(request -> !request.log().isEmpty()).toList();
        jdbc.sql("""
                        WITH logged AS (
                            SELECT r.id AS request_id, r.updated_at, logged.body
                            FROM unnest(CAST(:keys AS text[]), CAST(:logs AS text[])) AS logged(original_key, body)
                            JOIN service_requests r ON r.service_id = :itService AND r.original_key = logged.original_key),
                        activity AS (
                            INSERT INTO request_activity (request_id, actor_id, kind, created_at)
                            SELECT request_id, :reporter, 'COMMENTED', updated_at FROM logged
                            RETURNING id, kind, request_id)
                        INSERT INTO request_comments (activity_id, kind, body, internal)
                        SELECT activity.id, activity.kind, logged.body, true
                        FROM activity
                        JOIN logged ON logged.request_id = activity.request_id
                        """)
                .param("itService", itService.id().value())
                .param("reporter", UserId.MIGRATION_ACCOUNT.value())
                .param(
                        "keys",
                        logged.stream().map(request -> request.origin().key()).toArray(String[]::new))
                .param("logs", logged.stream().map(PastRequest::log).toArray(String[]::new))
                .update();
    }

    private ServiceRequest map(ResultSet rs, int rowNum) throws SQLException {
        UUID assigneeId = rs.getObject("assignee_id", UUID.class);
        UUID teamId = rs.getObject("team_id", UUID.class);
        UUID sharedWith = rs.getObject("shared_with", UUID.class);
        UUID sharedWithCompany = rs.getObject("shared_with_company", UUID.class);
        String approval = rs.getString("approval");
        List<Answer> answers = json.readValue(rs.getString("answers"), ANSWER_ROWS).stream()
                .map(row -> new Answer(
                        new FieldId(row.fieldId()),
                        row.label(),
                        row.kind() == null ? FieldKind.SHORT_TEXT : row.kind(),
                        row.value()))
                .toList();
        UUID requestTypeId = rs.getObject("request_type_id", UUID.class);
        return new ServiceRequest(
                new RequestId(rs.getObject("id", UUID.class)),
                new RequestKey(new ItServiceKey(rs.getString("service_key")), rs.getInt("number")),
                requestTypeId == null ? null : new RequestTypeId(requestTypeId),
                rs.getString("request_type_name"),
                WorkCategory.valueOf(rs.getString("work_category")),
                new RequestContent(rs.getString("summary"), rs.getString("details"), answers),
                new WorkflowStatus(
                        new StatusId(rs.getObject("status_id", UUID.class)),
                        rs.getString("status_name"),
                        StatusCategory.valueOf(rs.getString("status_category"))),
                json.readValue(rs.getString("next_statuses"), STATUS_ROWS).stream()
                        .map(JdbcServiceRequests::status)
                        .toList(),
                Priority.valueOf(rs.getString("priority")),
                new Participant(new UserId(rs.getObject("reporter_id", UUID.class)), rs.getString("reporter_name")),
                json.readValue(rs.getString("reporter_organizations"), ORGANIZATION_ROWS).stream()
                        .map(row -> new Organization(new OrganizationId(row.id()), row.name()))
                        .toList(),
                assigneeId == null ? null : new Participant(new UserId(assigneeId), rs.getString("assignee_name")),
                teamId == null ? null : new TeamRef(new TeamId(teamId), rs.getString("team_name")),
                sharedWith != null
                        ? new CustomerScope(
                                CustomerScope.Kind.ORGANIZATION, sharedWith, rs.getString("shared_with_name"))
                        : sharedWithCompany != null
                                ? new CustomerScope(
                                        CustomerScope.Kind.COMPANY,
                                        sharedWithCompany,
                                        rs.getString("shared_with_company_name"))
                                : null,
                json.readValue(rs.getString("participants"), PARTICIPANT_ROWS).stream()
                        .map(row -> new Participant(new UserId(row.id()), row.displayName()))
                        .toList(),
                approval == null ? null : pendingApproval(json.readValue(approval, ApprovalRow.class)),
                Labels.parse(rs.getString("labels")),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant(),
                origin(rs));
    }

    private static @Nullable ImportedOrigin origin(ResultSet rs) throws SQLException {
        String key = rs.getString("original_key");
        return key == null
                ? null
                : new ImportedOrigin(
                        key,
                        rs.getString("original_reporter"),
                        rs.getString("original_customer"),
                        rs.getString("original_assignee"));
    }

    private static PendingApproval pendingApproval(ApprovalRow row) {
        return new PendingApproval(
                participants(row.approvers()),
                participants(row.approvedBy()),
                row.voters().stream().map(UserId::new).collect(Collectors.toSet()),
                row.delegations().stream()
                        .map(delegation -> new ApprovalDelegation(
                                new UserId(delegation.delegator()),
                                new Participant(new UserId(delegation.id()), delegation.displayName())))
                        .toList(),
                row.needed(),
                status(row.approved()),
                status(row.declined()));
    }

    private static List<Participant> participants(List<ApproverRow> rows) {
        return rows.stream()
                .map(approver -> new Participant(new UserId(approver.id()), approver.displayName()))
                .toList();
    }

    private static WorkflowStatus status(StatusRow row) {
        return new WorkflowStatus(new StatusId(row.id()), row.name(), row.category());
    }
}
