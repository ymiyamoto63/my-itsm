package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.alerting.alert.domain.AlertStatus;
import com.example.backend.alerting.alert.domain.EscalationTarget;
import com.example.backend.analytics.audit.domain.AuditAction;
import com.example.backend.configuration.asset.domain.AssetRelationKind;
import com.example.backend.configuration.servicecatalog.domain.ServiceTier;
import com.example.backend.integration.automation.domain.Delay;
import com.example.backend.integration.automation.domain.RuleRun;
import com.example.backend.integration.automation.domain.Trigger;
import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.platform.branding.domain.BrandColor;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.identity.domain.ApiTokenScope;
import com.example.backend.platform.identity.domain.AttemptKind;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.itservice.domain.Audience;
import com.example.backend.platform.itservice.domain.FieldKind;
import com.example.backend.platform.itservice.domain.PortalColor;
import com.example.backend.platform.itservice.domain.PortalIcon;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.platform.team.domain.AssignmentMethod;
import com.example.backend.platform.workflow.domain.ApprovalScope;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.selfservice.announcement.domain.Tone;
import com.example.backend.servicedesk.link.domain.LinkKind;
import com.example.backend.servicedesk.recurringwork.domain.Frequency;
import com.example.backend.servicedesk.recurringwork.domain.HolidayPolicy;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.QueueOrder;
import com.example.backend.servicedesk.request.domain.ReplyReview;
import com.example.backend.servicedesk.request.domain.SlaCondition;
import com.example.backend.servicedesk.servicefile.domain.FileState;
import com.example.backend.servicedesk.sla.domain.SlaStart;
import com.example.backend.servicedesk.sla.domain.SlaStop;
import com.example.backend.servicedesk.task.domain.TaskStatus;
import com.example.backend.servicedesk.triage.domain.ImpactLevel;
import com.example.backend.servicedesk.triage.domain.Urgency;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class DatabaseSchemaTest extends ApiTest {

    private static final Pattern QUOTED = Pattern.compile("'([A-Z][A-Z0-9_]*)'");
    private static final Pattern CAMEL_HUMP = Pattern.compile("(?<=[a-z])(?=[A-Z])");
    private static final Pattern INSERTED_COLUMNS = Pattern.compile("(?i)INSERT\\s+INTO\\s+\\w+\\s*\\([^)]*\\)");
    private static final Pattern ASSIGNMENTS =
            Pattern.compile("(?is)\\bSET\\s+(.*?)(?=\\bWHERE\\b|\\bRETURNING\\b|\"\"\"|\";|$)");
    private static final Pattern ASSIGNED_COLUMN = Pattern.compile("\\b\\w+\\s*=(?!=)");

    private static final Map<String, String> NAMES_THAT_MAY_REPEAT = Map.of(
            "change_freezes", "the same name returns every year (year-end); the period tells them apart",
            "services", "the key identifies a service and is shown beside the name",
            "api_tokens", "a label the owner gives each token; the owner revokes tokens by their own row",
            "oauth_clients", "a client registers itself and shows its own name; the client ID identifies it",
            "alert_integrations", "opened from the list of the service, each with its own secret URL",
            "automation_rules", "opened from the list of the service; the order and the conditions tell rules apart",
            "request_webhooks", "opened from the list of the service, each with its own secret URL",
            "department_holidays", "the date is the key; two holidays may share a name such as a substitute day",
            "branding", "a single row");

    private static final Map<String, String> REQUEST_REFERENCES_THAT_MAY_GO = Map.of(
            "request_type_id n", "the request keeps the name of its request type",
            "shared_with n", "deleting the organization ends the sharing; the reporter still sees the request",
            "shared_with_company n", "deleting the company ends the sharing; the reporter still sees the request",
            "team_id n", "a deleted team leaves the request to be routed again; the history keeps the team's name");

    private static final Map<String, Set<String>> KNOWN_VALUES = Map.ofEntries(
            Map.entry("users_role_is_known", namesOf(new Role[] {Role.CUSTOMER, Role.AGENT})),
            Map.entry("request_type_fields_kind_is_known", namesOf(FieldKind.values())),
            Map.entry("workflow_statuses_category_is_known", namesOf(StatusCategory.values())),
            Map.entry("service_requests_priority_is_known", namesOf(Priority.values())),
            Map.entry("request_activity_kind_is_known", activityKinds()),
            Map.entry("request_activity_reply_review_is_known", namesOf(ReplyReview.State.values())),
            Map.entry("department_working_hours_day_of_week_is_known", namesOf(DayOfWeek.values())),
            Map.entry("maintenance_windows_day_of_week_is_known", namesOf(DayOfWeek.values())),
            Map.entry("recurring_works_weekday_is_known", namesOf(DayOfWeek.values())),
            Map.entry("recurring_works_priority_is_known", namesOf(Priority.values())),
            Map.entry("recurring_works_frequency_is_known", namesOf(Frequency.values())),
            Map.entry("recurring_works_holiday_policy_is_known", namesOf(HolidayPolicy.values())),
            Map.entry("plan_sla_goals_priority_is_known", namesOf(Priority.values())),
            Map.entry("request_type_sla_goals_priority_is_known", namesOf(Priority.values())),
            Map.entry("sla_metrics_starts_on_is_known", namesOf(SlaStart.values())),
            Map.entry("sla_metrics_stops_on_is_known", namesOf(SlaStop.values())),
            Map.entry("sla_metrics_paused_in_is_known", namesOf(StatusCategory.values())),
            Map.entry("sla_metric_goals_priority_is_known", namesOf(Priority.values())),
            Map.entry("saved_queue_filters_statuses_is_known", namesOf(StatusCategory.values())),
            Map.entry("saved_queue_filters_priorities_is_known", namesOf(Priority.values())),
            Map.entry("saved_queue_filters_sla_is_known", namesOf(SlaCondition.values())),
            Map.entry("saved_queue_filters_queue_order_is_known", namesOf(QueueOrder.values())),
            Map.entry("automation_rules_fires_on_is_known", namesOf(Trigger.values())),
            Map.entry("automation_rules_delay_unit_is_known", namesOf(Delay.Unit.values())),
            Map.entry("automation_runs_outcome_is_known", namesOf(RuleRun.Outcome.values())),
            Map.entry("request_types_work_category_is_known", namesOf(WorkCategory.values())),
            Map.entry("service_requests_work_category_is_known", namesOf(WorkCategory.values())),
            Map.entry("saved_queue_filters_work_categories_is_known", namesOf(WorkCategory.values())),
            Map.entry("service_requests_change_risk_is_known", namesOf(ChangeRisk.values())),
            Map.entry("workflow_statuses_approval_scope_is_known", namesOf(ApprovalScope.values())),
            Map.entry("request_links_kind_is_known", namesOf(LinkKind.values())),
            Map.entry("asset_relations_kind_is_known", namesOf(AssetRelationKind.values())),
            Map.entry("customer_notice_templates_event_is_known", namesOf(CustomerEvent.values())),
            Map.entry("services_portal_color_is_known", namesOf(PortalColor.values())),
            Map.entry("services_portal_icon_is_known", namesOf(PortalIcon.values())),
            Map.entry("branding_color_is_known", namesOf(BrandColor.values())),
            Map.entry("alerts_priority_is_known", namesOf(Priority.values())),
            Map.entry("alerts_status_is_known", namesOf(AlertStatus.values())),
            Map.entry("escalation_steps_target_is_known", namesOf(EscalationTarget.values())),
            Map.entry("limited_attempts_kind_is_known", namesOf(AttemptKind.values())),
            Map.entry("api_tokens_scope_is_known", namesOf(ApiTokenScope.values())),
            Map.entry("audit_entries_action_is_known", namesOf(AuditAction.values())),
            Map.entry("teams_assignment_is_known", namesOf(AssignmentMethod.values())),
            Map.entry("staff_fields_kind_is_known", namesOf(FieldKind.values())),
            Map.entry("announcements_tone_is_known", namesOf(Tone.values())),
            Map.entry("articles_audience_is_known", namesOf(Audience.values())),
            Map.entry("service_files_audience_is_known", namesOf(Audience.values())),
            Map.entry("service_files_state_is_known", namesOf(FileState.values())),
            Map.entry("change_records_result_is_known", namesOf(ChangeResult.values())),
            Map.entry("request_tasks_status_is_known", namesOf(TaskStatus.values())),
            Map.entry("request_assessments_impact_is_known", namesOf(ImpactLevel.values())),
            Map.entry("request_assessments_urgency_is_known", namesOf(Urgency.values())),
            Map.entry("services_tier_is_known", namesOf(ServiceTier.values())),
            Map.entry("department_members_role_is_known", namesOf(DepartmentRole.values())));

    @Test
    void everyForeignKeyIsBackedByAnIndex() {
        var unindexed = jdbc.sql("""
                        SELECT c.conrelid::regclass || '.' || c.conname
                        FROM pg_constraint c
                        WHERE c.contype = 'f'
                          AND NOT EXISTS (
                              SELECT 1
                              FROM pg_index i
                              WHERE i.indrelid = c.conrelid
                                AND (string_to_array(i.indkey::text, ' ')::int2[])[1:cardinality(c.conkey)] @> c.conkey
                                AND (string_to_array(i.indkey::text, ' ')::int2[])[1:cardinality(c.conkey)] <@ c.conkey)
                        """).query(String.class).list();

        assertThat(unindexed)
                .as("foreign keys without an index on their columns")
                .isEmpty();
    }

    @Test
    void aRequestLosesWhatItReferencesOnlyWhereThatIsMeant() {
        var loosened = jdbc.sql("""
                        SELECT a.attname || ' ' || c.confdeltype::text
                        FROM pg_constraint c
                        JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
                        WHERE c.contype = 'f' AND c.conrelid = 'service_requests'::regclass
                          AND c.confdeltype IN ('c', 'n', 'd')
                        """).query(String.class).set();

        assertThat(loosened)
                .as("foreign keys of service_requests that delete the request or forget what it referenced")
                .isEqualTo(REQUEST_REFERENCES_THAT_MAY_GO.keySet());
    }

    @Test
    void everyTableHasAKey() {
        var keyless = jdbc.sql("""
                        SELECT c.relname
                        FROM pg_class c
                        JOIN pg_namespace n ON n.oid = c.relnamespace
                        WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p') AND c.relname NOT LIKE 'flyway%'
                          AND NOT EXISTS (
                              SELECT 1 FROM pg_index i
                              WHERE i.indrelid = c.oid AND i.indisunique AND i.indpred IS NULL)
                        """).query(String.class).list();

        assertThat(keyless)
                .as("tables without a primary key or a unique index over every row")
                .isEmpty();
    }

    @Test
    void noIndexIsCoveredByAnother() {
        var redundant = jdbc.sql("""
                        WITH keys AS (
                            SELECT i.indexrelid, i.indrelid, i.indisunique,
                                   i.indexprs IS NULL AND i.indnatts = i.indnkeyatts AS bare,
                                   (string_to_array(i.indkey::text, ' ')::int2[])[1:i.indnkeyatts] AS columns
                            FROM pg_index i
                            JOIN pg_class t ON t.oid = i.indrelid
                            JOIN pg_namespace n ON n.oid = t.relnamespace
                            WHERE n.nspname = 'public' AND i.indpred IS NULL)
                        SELECT a.indexrelid::regclass || ' (covered by ' || b.indexrelid::regclass || ')'
                        FROM keys a
                        JOIN keys b ON b.indrelid = a.indrelid AND b.indexrelid <> a.indexrelid
                        WHERE a.bare AND b.columns[1:cardinality(a.columns)] = a.columns
                          AND (NOT a.indisunique OR (b.indisunique AND b.columns = a.columns))
                        """).query(String.class).list();

        assertThat(redundant)
                .as("indexes whose columns start another index, so that index already serves them")
                .isEmpty();
    }

    @Test
    void noColumnUsesATypeTheDesignAvoids() {
        var avoided = jdbc.sql("""
                        SELECT table_name || '.' || column_name || ' ' || data_type
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name NOT LIKE 'flyway%'
                          AND (ltrim(udt_name, '_') IN ('bpchar', 'varchar', 'money', 'float4', 'float8', 'json', 'timetz')
                               OR column_default LIKE 'nextval(%')
                        """).query(String.class).list();

        assertThat(avoided)
                .as("columns of char/varchar(n), money, floating point, json, timetz or serial: use text, numeric,"
                        + " jsonb, timestamptz and uuidv7() instead")
                .isEmpty();
    }

    @Test
    void booleansAreNeverNull() {
        var nullable = jdbc.sql("""
                        SELECT table_name || '.' || column_name
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND data_type = 'boolean' AND is_nullable = 'YES'
                        """).query(String.class).list();

        assertThat(nullable)
                .as("boolean columns that allow null, so they have a third, unnamed state")
                .isEmpty();
    }

    @Test
    void namesAreUniqueUnlessDuplicatesAreMeant() {
        var duplicable = jdbc.sql("""
                        SELECT c.table_name
                        FROM information_schema.columns c
                        WHERE c.table_schema = 'public' AND c.column_name = 'name'
                          AND NOT EXISTS (
                              SELECT 1 FROM pg_index i
                              WHERE i.indrelid = (quote_ident(c.table_name))::regclass AND i.indisunique
                                AND pg_get_indexdef(i.indexrelid) ~ '\\mname\\M')
                        """).query(String.class).set();

        assertThat(duplicable)
                .as("tables whose name may repeat: add a unique index on the name, or say here why repeats are meant")
                .containsExactlyInAnyOrderElementsOf(NAMES_THAT_MAY_REPEAT.keySet());
    }

    @Test
    void secretsAreStoredOnlyAsHashes() {
        var plain = jdbc.sql("""
                        SELECT table_name || '.' || column_name
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND column_name ~ '(password|secret|token)'
                          AND column_name !~ '_hash$'
                        """).query(String.class).list();

        assertThat(plain)
                .as("columns that look like they hold a password, secret or token rather than its hash")
                .isEmpty();
    }

    @Test
    void checkedValuesMatchTheJavaEnums() {
        Map<String, Set<String>> inDatabase = jdbc
                .sql("""
                        SELECT conname, pg_get_constraintdef(oid) AS definition
                        FROM pg_constraint
                        WHERE contype = 'c' AND conname LIKE '%\\_is\\_known'
                        """)
                .query((rs, rowNum) -> Map.entry(rs.getString("conname"), quotedValues(rs.getString("definition"))))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        assertThat(inDatabase).isEqualTo(KNOWN_VALUES);
    }

    @Test
    void everyColumnIsReadSomewhere() throws IOException {
        List<String> sources =
                mainSources().stream().map(DatabaseSchemaTest::writesRemoved).toList();
        var columns = jdbc.sql("""
                        SELECT c.table_name, c.column_name
                        FROM information_schema.columns c
                        WHERE c.table_schema = 'public' AND c.table_name NOT LIKE 'flyway%'
                          AND NOT EXISTS (
                              SELECT 1
                              FROM pg_constraint k
                              JOIN pg_attribute a ON a.attrelid = k.conrelid AND a.attnum = ANY(k.conkey)
                              WHERE k.contype IN ('p', 'u')
                                AND k.conrelid = ('public.' || c.table_name)::regclass AND a.attname = c.column_name)
                        ORDER BY 1, 2
                        """)
                .query((rs, row) -> List.of(rs.getString(1), rs.getString(2)))
                .list();

        assertThat(columns.stream()
                        .filter(column -> sources.stream()
                                .noneMatch(
                                        source -> mentions(source, column.get(0)) && mentions(source, column.get(1))))
                        .map(column -> column.get(0) + "." + column.get(1)))
                .as("columns that no source mentioning their table reads (they are only written)")
                .isEmpty();
    }

    private static boolean mentions(String source, String name) {
        return Pattern.compile("\\b" + name + "\\b").matcher(source).find();
    }

    private static List<String> mainSources() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            return files.filter(file -> file.toString().endsWith(".java"))
                    .map(DatabaseSchemaTest::contentOf)
                    .toList();
        }
    }

    private static String contentOf(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String writesRemoved(String sources) {
        String withoutInserts = INSERTED_COLUMNS.matcher(sources).replaceAll("");
        return ASSIGNMENTS
                .matcher(withoutInserts)
                .replaceAll(match -> Matcher.quoteReplacement(
                        ASSIGNED_COLUMN.matcher(match.group(1)).replaceAll("")));
    }

    private static Set<String> quotedValues(String definition) {
        return QUOTED.matcher(definition).results().map(match -> match.group(1)).collect(Collectors.toSet());
    }

    private static Set<String> namesOf(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).collect(Collectors.toSet());
    }

    private static Set<String> activityKinds() {
        return Arrays.stream(ActivityChange.class.getPermittedSubclasses())
                .map(kind ->
                        CAMEL_HUMP.matcher(kind.getSimpleName()).replaceAll("_").toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }
}
