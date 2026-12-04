package com.example.backend.servicedesk.request.web;

import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import java.util.List;

record SlaResponse(String request, List<Clock> clocks) {

    record Clock(SlaMetric metric, SlaClock.Phase phase, long goalMinutes, long elapsedMinutes) {}

    static SlaResponse of(RequestKey key, List<SlaClock> clocks) {
        return new SlaResponse(
                key.value(),
                clocks.stream()
                        .map(clock -> new Clock(
                                clock.metric(),
                                clock.phase(),
                                clock.goal().toMinutes(),
                                clock.elapsed().toMinutes()))
                        .toList());
    }
}
