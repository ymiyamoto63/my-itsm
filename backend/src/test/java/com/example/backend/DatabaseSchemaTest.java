package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.identity.domain.Role;
import com.example.backend.project.domain.FieldKind;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.Priority;
import com.example.backend.request.domain.RequestStatus;
import com.example.backend.request.domain.SlaMetric;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class DatabaseSchemaTest extends ApiTest {

    private static final Pattern QUOTED = Pattern.compile("'([A-Z_]+)'");
    private static final Pattern CAMEL_HUMP = Pattern.compile("(?<=[a-z])(?=[A-Z])");

    private static final Map<String, Set<String>> KNOWN_VALUES = Map.of(
            "users_role_is_known", namesOf(Role.values()),
            "request_type_fields_kind_is_known", namesOf(FieldKind.values()),
            "service_requests_status_is_known", namesOf(RequestStatus.values()),
            "service_requests_priority_is_known", namesOf(Priority.values()),
            "request_activity_kind_is_known", activityKinds(),
            "project_working_hours_day_of_week_is_known", namesOf(DayOfWeek.values()),
            "project_sla_goals_metric_is_known", namesOf(SlaMetric.values()),
            "project_sla_goals_priority_is_known", namesOf(Priority.values()));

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
