package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlaGoalsTest {

    @Test
    void goalIsAWholeNumberOfMinutesUpToAThousandHours() {
        assertThat(goal(SlaMetric.RESOLUTION, Priority.HIGH, Duration.ofMinutes(1))
                        .target())
                .isEqualTo(Duration.ofMinutes(1));
        assertThat(goal(SlaMetric.RESOLUTION, Priority.HIGH, SlaGoal.LONGEST).target())
                .isEqualTo(SlaGoal.LONGEST);
        assertThatThrownBy(() -> goal(SlaMetric.RESOLUTION, Priority.HIGH, Duration.ZERO))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> goal(SlaMetric.RESOLUTION, Priority.HIGH, Duration.ofMinutes(-5)))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> goal(SlaMetric.RESOLUTION, Priority.HIGH, SlaGoal.LONGEST.plusMinutes(1)))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> goal(SlaMetric.RESOLUTION, Priority.HIGH, Duration.ofSeconds(90)))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> goal(
                        SlaMetric.RESOLUTION,
                        Priority.HIGH,
                        Duration.ofMinutes(1).plusNanos(1)))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void findsTheTargetForAMetricAndPriority() {
        SlaGoals goals = new SlaGoals(List.of(
                goal(SlaMetric.RESOLUTION, Priority.HIGH, Duration.ofHours(8)),
                goal(SlaMetric.FIRST_RESPONSE, Priority.HIGH, Duration.ofHours(1)),
                goal(SlaMetric.FIRST_RESPONSE, Priority.LOW, Duration.ofHours(4))));

        assertThat(goals.targetFor(SlaMetric.FIRST_RESPONSE, Priority.HIGH)).contains(Duration.ofHours(1));
        assertThat(goals.targetFor(SlaMetric.RESOLUTION, Priority.HIGH)).contains(Duration.ofHours(8));
        assertThat(goals.targetFor(SlaMetric.FIRST_RESPONSE, Priority.LOW)).contains(Duration.ofHours(4));
        assertThat(goals.targetFor(SlaMetric.RESOLUTION, Priority.LOW)).isEmpty();
        assertThat(goals.goals())
                .extracting(SlaGoal::metric, SlaGoal::priority)
                .containsExactly(
                        tuple(SlaMetric.FIRST_RESPONSE, Priority.HIGH),
                        tuple(SlaMetric.FIRST_RESPONSE, Priority.LOW),
                        tuple(SlaMetric.RESOLUTION, Priority.HIGH));
    }

    @Test
    void aMetricAndPriorityHaveOneGoal() {
        assertThatThrownBy(() -> new SlaGoals(List.of(
                        goal(SlaMetric.RESOLUTION, Priority.HIGH, Duration.ofHours(8)),
                        goal(SlaMetric.RESOLUTION, Priority.HIGH, Duration.ofHours(9)))))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void standardGoalsTightenWithPriority() {
        SlaGoals standard = SlaGoals.standard();

        assertThat(List.of(Priority.values()).stream()
                        .map(priority -> standard.targetFor(SlaMetric.FIRST_RESPONSE, priority)
                                .orElseThrow()))
                .containsExactly(
                        Duration.ofMinutes(30),
                        Duration.ofHours(1),
                        Duration.ofHours(4),
                        Duration.ofHours(8),
                        Duration.ofHours(16));
        assertThat(List.of(Priority.values()).stream()
                        .map(priority -> standard.targetFor(SlaMetric.RESOLUTION, priority)
                                .orElseThrow()))
                .containsExactly(
                        Duration.ofHours(4),
                        Duration.ofHours(8),
                        Duration.ofHours(16),
                        Duration.ofHours(40),
                        Duration.ofHours(80));
    }

    private static SlaGoal goal(SlaMetric metric, Priority priority, Duration target) {
        return new SlaGoal(metric, priority, target);
    }
}
