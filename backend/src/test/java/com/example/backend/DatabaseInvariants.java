package com.example.backend;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;

final class DatabaseInvariants {

    private static final Map<String, String> BROKEN_ROWS = brokenRows();

    private DatabaseInvariants() {}

    static Set<String> brokenIn(JdbcClient jdbc) {
        Set<String> broken = new LinkedHashSet<>();
        BROKEN_ROWS.forEach((invariant, query) -> broken.addAll(jdbc.sql(query)
                .query((rs, rowNum) -> invariant + ": " + rs.getString(1))
                .list()));
        return broken;
    }

    private static Map<String, String> brokenRows() {
        Map<String, String> queries = new LinkedHashMap<>();
        queries.put("an open request's team belongs to the department of the request's service", """
                SELECT r.id::text FROM service_requests r
                JOIN services s ON s.id = r.service_id
                JOIN teams t ON t.id = r.team_id
                JOIN workflow_statuses status ON status.id = r.status_id
                WHERE t.department_id <> s.department_id AND status.category NOT IN ('RESOLVED', 'CLOSED')
                """);
        queries.put("an unfinished task's team belongs to the department of the request's service", """
                SELECT k.id::text FROM request_tasks k
                JOIN service_requests r ON r.id = k.request_id
                JOIN services s ON s.id = r.service_id
                JOIN teams t ON t.id = k.team_id
                WHERE t.department_id <> s.department_id AND k.status <> 'DONE'
                """);
        queries.put("a task template's team belongs to the department of the request type's service", """
                SELECT k.id::text FROM request_type_tasks k
                JOIN request_types rt ON rt.id = k.request_type_id
                JOIN services s ON s.id = rt.service_id
                JOIN teams t ON t.id = k.team_id
                WHERE t.department_id <> s.department_id
                """);
        queries.put("a request type's team belongs to the department of the request type's service", """
                SELECT rt.id::text || ' ' || t.id::text FROM request_type_teams rtt
                JOIN request_types rt ON rt.id = rtt.request_type_id
                JOIN services s ON s.id = rt.service_id
                JOIN teams t ON t.id = rtt.team_id
                WHERE t.department_id <> s.department_id
                """);
        queries.put("a staff field value belongs to a field of the request's service", """
                SELECT v.request_id::text || ' ' || v.field_id::text FROM staff_field_values v
                JOIN staff_fields f ON f.id = v.field_id
                JOIN service_requests r ON r.id = v.request_id
                WHERE f.service_id <> r.service_id
                """);
        queries.put("a request's contract and plan belong to the request's service", """
                SELECT r.id::text FROM service_requests r
                LEFT JOIN contracts c ON c.id = r.contract_id
                LEFT JOIN service_plans p ON p.id = r.plan_id
                WHERE c.service_id <> r.service_id OR p.service_id <> r.service_id
                """);
        queries.put("a contract's plan and options belong to the contract's service", """
                SELECT c.id::text FROM contracts c
                JOIN service_plans p ON p.id = c.plan_id
                WHERE p.service_id <> c.service_id
                UNION
                SELECT c.id::text FROM contract_options co
                JOIN contracts c ON c.id = co.contract_id
                JOIN service_options o ON o.id = co.option_id
                WHERE o.service_id <> c.service_id
                """);
        queries.put("a pending approval waits in the request's current status", """
                SELECT a.request_id::text FROM request_approvals a
                JOIN service_requests r ON r.id = a.request_id
                WHERE a.status_id <> r.status_id
                """);
        queries.put("a pending approval still needs approvals", """
                SELECT a.request_id::text FROM request_approvals a
                WHERE (SELECT count(*) FROM request_approval_approvers p
                       WHERE p.approval_id = a.id AND p.approved_at IS NOT NULL) >= a.approvals_needed
                """);
        queries.put("a pending approval has enough approvers to pass", """
                SELECT a.request_id::text FROM request_approvals a
                WHERE (SELECT count(*) FROM request_approval_approvers p WHERE p.approval_id = a.id) < a.approvals_needed
                """);
        return Collections.unmodifiableMap(queries);
    }
}
