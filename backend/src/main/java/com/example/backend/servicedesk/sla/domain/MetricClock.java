package com.example.backend.servicedesk.sla.domain;

import com.example.backend.servicedesk.request.domain.SlaClock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public record MetricClock(SlaMetricId metric, SlaClock clock) {

    public boolean isStopped() {
        return clock.phase() == SlaClock.Phase.STOPPED;
    }

    public static List<SlaClock> preferKept(List<MetricClock> live, List<MetricClock> kept, boolean settled) {
        Map<SlaMetricId, SlaClock> keptByMetric =
                kept.stream().collect(Collectors.toMap(MetricClock::metric, MetricClock::clock));
        List<SlaClock> clocks = new ArrayList<>();
        for (MetricClock measured : live) {
            SlaClock result = keptByMetric.get(measured.metric());
            if (result != null && measured.isStopped()) {
                clocks.add(new SlaClock(
                        measured.clock().metric(), SlaClock.Phase.STOPPED, result.goal(), result.elapsed()));
            } else if (!settled) {
                clocks.add(measured.clock());
            }
        }
        Set<SlaMetricId> measured = live.stream().map(MetricClock::metric).collect(Collectors.toSet());
        kept.stream()
                .filter(result -> !measured.contains(result.metric()))
                .map(MetricClock::clock)
                .forEach(clocks::add);
        return List.copyOf(clocks);
    }
}
