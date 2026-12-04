package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlaConditionTest {

    @Test
    void anyMatchesEveryRequest() {
        assertThat(SlaCondition.ANY.matches(List.of())).isTrue();
    }

    @Test
    void atRiskIsARunningClockWithAtMostAnHourLeft() {
        assertThat(SlaCondition.AT_RISK.matches(List.of(clock(SlaClock.Phase.RUNNING, 60))))
                .isTrue();
        assertThat(SlaCondition.AT_RISK.matches(List.of(clock(SlaClock.Phase.PAUSED, 0))))
                .isTrue();
        assertThat(SlaCondition.AT_RISK.matches(List.of(clock(SlaClock.Phase.RUNNING, 61))))
                .isFalse();
        assertThat(SlaCondition.AT_RISK.matches(List.of(clock(SlaClock.Phase.RUNNING, -1))))
                .isFalse();
        assertThat(SlaCondition.AT_RISK.matches(List.of(clock(SlaClock.Phase.STOPPED, 30))))
                .isFalse();
        assertThat(SlaCondition.AT_RISK.matches(
                        List.of(clock(SlaClock.Phase.RUNNING, 120), clock(SlaClock.Phase.RUNNING, 30))))
                .isTrue();
    }

    @Test
    void breachedIsAClockPastItsGoalEvenWhenStopped() {
        assertThat(SlaCondition.BREACHED.matches(List.of(clock(SlaClock.Phase.STOPPED, -1))))
                .isTrue();
        assertThat(SlaCondition.BREACHED.matches(List.of(clock(SlaClock.Phase.RUNNING, 0))))
                .isFalse();
        assertThat(SlaCondition.BREACHED.matches(List.of())).isFalse();
    }

    private static SlaClock clock(SlaClock.Phase phase, int remainingMinutes) {
        Duration goal = Duration.ofHours(4);
        return new SlaClock(SlaMetric.RESOLUTION, phase, goal, goal.minusMinutes(remainingMinutes));
    }
}
