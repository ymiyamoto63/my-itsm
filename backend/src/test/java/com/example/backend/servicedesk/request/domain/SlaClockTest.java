package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SlaClockTest {

    @ParameterizedTest
    @CsvSource({
        "STOPPED, 59, false, true, 1",
        "STOPPED, 60, false, true, 0",
        "STOPPED, 61, true, false, -1",
        "RUNNING, 60, false, false, 0",
        "RUNNING, 61, true, false, -1",
        "PAUSED, 30, false, false, 30"
    })
    void aClockIsMetOnlyWhenItStoppedWithinTheGoal(
            SlaClock.Phase phase, long elapsedMinutes, boolean breached, boolean met, long remainingMinutes) {
        SlaClock clock = new SlaClock("着手まで", phase, Duration.ofMinutes(60), Duration.ofMinutes(elapsedMinutes));

        assertThat(clock.isBreached()).isEqualTo(breached);
        assertThat(clock.isMet()).isEqualTo(met);
        assertThat(clock.remaining()).isEqualTo(Duration.ofMinutes(remainingMinutes));
    }
}
