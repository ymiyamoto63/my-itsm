package com.example.backend.servicedesk.slametric.domain;

import com.example.backend.servicedesk.request.domain.SlaClock;
import java.time.Duration;

public record CustomSlaClock(String metric, SlaClock.Phase phase, Duration goal, Duration elapsed) {

    public Duration remaining() {
        return goal.minus(elapsed);
    }

    public boolean isBreached() {
        return elapsed.compareTo(goal) > 0;
    }

    public boolean isMet() {
        return phase == SlaClock.Phase.STOPPED && !isBreached();
    }
}
