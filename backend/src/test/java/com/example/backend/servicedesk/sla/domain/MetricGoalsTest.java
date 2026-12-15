package com.example.backend.servicedesk.sla.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MetricGoalsTest {

    private static final SlaMetricId RESOLUTION = new SlaMetricId(UUID.randomUUID());

    @Test
    @Requirement(id = "R69-0-107")
    void goalsCannotBeOutsideTheAllowedTargets() {
        assertThatThrownBy(() -> new MetricGoals(Map.of(RESOLUTION, Map.of(Priority.MEDIUM, Duration.ZERO))))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-108")
    void goalsReplaceTheGoalsOfTheirMetricOnlyForTheirPriorities() {
        SlaMetric resolution = metric(RESOLUTION);
        SlaMetric other = metric(new SlaMetricId(UUID.randomUUID()));
        MetricGoals goals = new MetricGoals(Map.of(RESOLUTION, Map.of(Priority.HIGH, Duration.ofHours(1))));

        assertThat(goals.applyTo(resolution).goals())
                .isEqualTo(Map.of(Priority.HIGH, Duration.ofHours(1), Priority.LOW, Duration.ofHours(8)));
        assertThat(goals.applyTo(other)).isEqualTo(other);
        assertThat(MetricGoals.NONE.applyTo(resolution)).isEqualTo(resolution);
        SlaMetric unsaved = new SlaMetric(null, "解決", SlaStart.REQUEST_CREATED, SlaStop.RESOLVED, Set.of(), Map.of());
        assertThat(goals.applyTo(unsaved)).isEqualTo(unsaved);
    }

    private static SlaMetric metric(SlaMetricId id) {
        return new SlaMetric(
                id,
                "解決",
                SlaStart.REQUEST_CREATED,
                SlaStop.RESOLVED,
                Set.of(),
                Map.of(Priority.HIGH, Duration.ofHours(4), Priority.LOW, Duration.ofHours(8)));
    }
}
