package com.example.backend.integration.digest.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaClock.Phase;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlaMarkTest {

    private static final Duration GOAL = Duration.ofHours(4);

    @Test
    void aBreachedClockOutranksOneThatIsAtRisk() {
        SlaClock late = new SlaClock("解決", Phase.RUNNING, GOAL, GOAL.plusMinutes(1));
        SlaClock soon = new SlaClock("初回の応答", Phase.RUNNING, GOAL, GOAL.minusMinutes(30));
        SlaClock calm = new SlaClock("初回の応答", Phase.RUNNING, GOAL, Duration.ofMinutes(5));

        assertThat(SlaMark.of(List.of(soon, late))).isEqualTo(SlaMark.BREACHED);
        assertThat(SlaMark.of(List.of(calm, soon))).isEqualTo(SlaMark.AT_RISK);
        assertThat(SlaMark.of(List.of(calm))).isEqualTo(SlaMark.NONE);
        assertThat(SlaMark.of(List.of())).isEqualTo(SlaMark.NONE);
        assertThat(SlaMark.BREACHED.needsAttention()).isTrue();
        assertThat(SlaMark.AT_RISK.needsAttention()).isTrue();
        assertThat(SlaMark.NONE.needsAttention()).isFalse();
        assertThat(SlaMark.NONE.label()).isEmpty();
    }
}
