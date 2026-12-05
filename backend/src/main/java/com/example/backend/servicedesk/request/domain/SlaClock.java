package com.example.backend.servicedesk.request.domain;

import java.time.Duration;

public record SlaClock(String metric, Phase phase, Duration goal, Duration elapsed) {

    public enum Phase {
        RUNNING,
        PAUSED,
        STOPPED
    }

    public Duration remaining() {
        return goal.minus(elapsed);
    }

    public boolean isBreached() {
        return elapsed.compareTo(goal) > 0;
    }

    public boolean isMet() {
        return phase == Phase.STOPPED && !isBreached();
    }
}
