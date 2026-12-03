package com.example.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.ApiTest;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ServiceAccountSchemaTest extends ApiTest {

    private static final String OWN_ROWS = "service_account_is_visible(service_account_id)";
    private static final Set<String> OWNERS = Set.of("service_requests", "assets", "organizations", "alerts");
    private static final String OF_REQUEST = "request_is_visible(request_id)";
    private static final Map<String, String> FOLLOWERS = Map.ofEntries(
            Map.entry("activity_mentions", "activity_is_visible(activity_id)"),
            Map.entry("alert_escalations", "alert_is_visible(alert_id)"),
            Map.entry("asset_relations", "(asset_is_visible(from_id) AND asset_is_visible(to_id))"),
            Map.entry(
                    "attachments",
                    "(((request_id IS NULL) OR request_is_visible(request_id))"
                            + " AND ((activity_id IS NULL) OR activity_is_visible(activity_id)))"),
            Map.entry("automation_runs", OF_REQUEST),
            Map.entry("change_records", OF_REQUEST),
            Map.entry("major_incidents", OF_REQUEST),
            Map.entry("organization_members", "organization_is_visible(organization_id)"),
            Map.entry(
                    "problem_records",
                    "(request_is_visible(request_id) AND ((fix_change_id IS NULL) OR request_is_visible(fix_change_id)))"),
            Map.entry("project_portal_organizations", "organization_is_visible(organization_id)"),
            Map.entry("request_activity", OF_REQUEST),
            Map.entry("request_approval_approvers", "approval_is_visible(approval_id)"),
            Map.entry("request_approvals", OF_REQUEST),
            Map.entry("request_articles", OF_REQUEST),
            Map.entry("request_assessments", OF_REQUEST),
            Map.entry("request_assets", "(request_is_visible(request_id) AND asset_is_visible(asset_id))"),
            Map.entry("request_labels", OF_REQUEST),
            Map.entry("request_links", "(request_is_visible(from_id) AND request_is_visible(to_id))"),
            Map.entry("request_participants", OF_REQUEST),
            Map.entry("request_services", OF_REQUEST),
            Map.entry("request_tasks", OF_REQUEST),
            Map.entry("satisfaction_ratings", OF_REQUEST),
            Map.entry("service_assets", "asset_is_visible(asset_id)"),
            Map.entry("staff_field_values", OF_REQUEST),
            Map.entry("webhook_alerts", OF_REQUEST),
            Map.entry("work_logs", OF_REQUEST));

    @Test
    void separatedTablesShowAndTakeOnlyRowsOfVisibleServiceAccounts() {
        Map<String, String> restrictive = new HashMap<>();
        jdbc.sql("""
                        SELECT c.relname, p.polname, p.polcmd, p.polroles = ARRAY[0::oid] AS everyone,
                               pg_get_expr(p.polqual, p.polrelid) AS shown,
                               pg_get_expr(p.polwithcheck, p.polrelid) AS taken
                        FROM pg_policy p
                        JOIN pg_class c ON c.oid = p.polrelid
                        WHERE NOT p.polpermissive
                        """).query(rs -> {
            String condition = rs.getString("shown");
            boolean wellFormed = rs.getString("polname").equals("service_account_visibility")
                    && rs.getString("polcmd").equals("*")
                    && rs.getBoolean("everyone")
                    && condition != null
                    && condition.equals(rs.getString("taken"));
            restrictive.put(rs.getString("relname"), wellFormed ? condition : "malformed " + condition);
        });

        Map<String, String> expected = new HashMap<>(FOLLOWERS);
        OWNERS.forEach(owner -> expected.put(owner, OWN_ROWS));
        assertThat(restrictive).isEqualTo(expected);
    }

    @Test
    void onlyTheOwnersHoldAServiceAccount() {
        var holders = jdbc.sql("""
                        SELECT table_name FROM information_schema.columns
                        WHERE table_schema = 'public' AND column_name = 'service_account_id'
                          AND table_name <> 'service_account_members'
                        """).query((rs, row) -> rs.getString(1)).list();

        assertThat(holders).containsExactlyInAnyOrderElementsOf(OWNERS);
    }

    @Test
    void namesAreUniqueOnlyInsideAServiceAccount() {
        var acrossServiceAccounts = jdbc.sql("""
                        SELECT i.indexrelid::regclass::text FROM pg_index i
                        WHERE i.indisunique AND NOT i.indisprimary
                          AND i.indrelid::regclass::text = ANY(:owners)
                          AND pg_get_indexdef(i.indexrelid) NOT LIKE '%service_account_id%'
                          AND NOT EXISTS (
                              SELECT 1 FROM pg_attribute a
                              WHERE a.attrelid = i.indrelid AND a.attnum = ANY(i.indkey) AND a.attname = 'id')
                        """)
                .param("owners", OWNERS.toArray(String[]::new))
                .query((rs, row) -> rs.getString(1))
                .list();

        assertThat(acrossServiceAccounts)
                .as("unique keys that reveal or block rows of other service accounts")
                .containsExactlyInAnyOrder("service_requests_project_number_key", "alerts_open_alias_idx");
    }

    @Test
    void aTablePointingAtSeparatedRowsFollowsThemThroughEveryPointer() {
        Set<String> separated =
                Stream.concat(OWNERS.stream(), FOLLOWERS.keySet().stream()).collect(Collectors.toSet());
        var unchecked = jdbc
                .sql("""
                        SELECT k.conrelid::regclass::text AS pointing, a.attname AS pointer
                        FROM pg_constraint k
                        JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = ANY(k.conkey)
                        WHERE k.contype = 'f' AND k.confrelid::regclass::text = ANY(:separated)
                          AND a.attname <> 'tenant_id'
                        """)
                .param("separated", separated.toArray(String[]::new))
                .query((rs, row) -> new String[] {rs.getString("pointing"), rs.getString("pointer")})
                .list()
                .stream()
                .filter(column -> !OWNERS.contains(column[0]))
                .filter(column -> !FOLLOWERS.getOrDefault(column[0], "").contains("(" + column[1] + ")"))
                .map(column -> column[0] + "." + column[1])
                .toList();

        assertThat(unchecked)
                .as(
                        "columns pointing at rows of a service account that their table's row level security does not follow")
                .isEmpty();
    }
}
