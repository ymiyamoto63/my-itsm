package com.example.backend.servicedesk.sla.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.servicedesk.request.domain.SlaClock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MetricClockTest {

    private static final SlaMetricId REPLY = new SlaMetricId(UUID.randomUUID());
    private static final SlaMetricId RESOLUTION = new SlaMetricId(UUID.randomUUID());
    private static final SlaMetricId REMOVED = new SlaMetricId(UUID.randomUUID());

    @Test
    @Requirement(id = "R69-0-110", value = "止まった SLA の時計は止まったときに残した結果で示し、指標の名前を変えても今の名前で出し、動いている時計は測り直す")
    void aStoppedMetricCountsWhatWasKeptUnderItsCurrentName() {
        List<SlaClock> clocks = MetricClock.preferKept(
                List.of(stopped(REPLY, "最初の返事", 90), running(RESOLUTION, "解決", 300)),
                List.of(stopped(REPLY, "初回応答", 20), stopped(REMOVED, "作業開始", 5)),
                false);

        assertThat(clocks)
                .containsExactly(
                        new SlaClock("最初の返事", SlaClock.Phase.STOPPED, Duration.ofMinutes(60), Duration.ofMinutes(20)),
                        running(RESOLUTION, "解決", 300).clock(),
                        stopped(REMOVED, "作業開始", 5).clock());
    }

    @Test
    @Requirement(id = "R69-0-110")
    void aRunningMetricIsMeasuredEvenIfAnEarlierResultWasKept() {
        assertThat(MetricClock.preferKept(
                        List.of(running(RESOLUTION, "解決", 30)), List.of(stopped(RESOLUTION, "解決", 10)), false))
                .containsExactly(running(RESOLUTION, "解決", 30).clock());
    }

    @Test
    @Requirement(id = "R69-0-110")
    void aSettledRequestCountsOnlyWhatWasKept() {
        assertThat(MetricClock.preferKept(
                        List.of(stopped(REPLY, "初回応答", 90), stopped(RESOLUTION, "解決", 300)),
                        List.of(stopped(RESOLUTION, "解決", 40)),
                        true))
                .containsExactly(stopped(RESOLUTION, "解決", 40).clock());
    }

    private static MetricClock stopped(SlaMetricId metric, String name, int minutes) {
        return new MetricClock(
                metric,
                new SlaClock(name, SlaClock.Phase.STOPPED, Duration.ofMinutes(60), Duration.ofMinutes(minutes)));
    }

    private static MetricClock running(SlaMetricId metric, String name, int minutes) {
        return new MetricClock(
                metric,
                new SlaClock(name, SlaClock.Phase.RUNNING, Duration.ofMinutes(60), Duration.ofMinutes(minutes)));
    }
}
