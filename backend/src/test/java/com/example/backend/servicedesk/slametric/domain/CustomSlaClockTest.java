package com.example.backend.servicedesk.slametric.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.servicedesk.request.domain.SlaClock;
import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CustomSlaClockTest {

    @ParameterizedTest
    @CsvSource({
        "STOPPED, 59, false, true",
        "STOPPED, 60, false, true",
        "STOPPED, 61, true, false",
        "RUNNING, 60, false, false",
        "RUNNING, 61, true, false",
        "PAUSED, 30, false, false"
    })
    void aClockIsMetOnlyWhenItStoppedWithinTheGoal(
            SlaClock.Phase phase, long elapsedMinutes, boolean breached, boolean met) {
        CustomSlaClock clock =
                new CustomSlaClock("作業開始まで", phase, Duration.ofMinutes(60), Duration.ofMinutes(elapsedMinutes));

        assertThat(clock.isBreached()).isEqualTo(breached);
        assertThat(clock.isMet()).isEqualTo(met);
    }
}
