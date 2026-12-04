package com.example.backend.servicedesk.request.domain;

import java.time.Duration;
import java.util.List;

public enum SlaCondition {
    ANY,
    AT_RISK,
    BREACHED;

    public static final Duration AT_RISK_WITHIN = Duration.ofHours(1);

    public boolean matches(List<SlaClock> clocks) {
        return switch (this) {
            case ANY -> true;
            case AT_RISK -> clocks.stream().anyMatch(SlaCondition::isAtRisk);
            case BREACHED -> clocks.stream().anyMatch(SlaClock::isBreached);
        };
    }

    private static boolean isAtRisk(SlaClock clock) {
        return clock.phase() != SlaClock.Phase.STOPPED
                && !clock.isBreached()
                && clock.remaining().compareTo(AT_RISK_WITHIN) <= 0;
    }
}
