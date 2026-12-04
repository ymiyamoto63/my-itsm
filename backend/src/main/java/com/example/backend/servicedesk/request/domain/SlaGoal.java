package com.example.backend.servicedesk.request.domain;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;

public record SlaGoal(SlaMetric metric, Priority priority, Duration target) {

    public static final Duration LONGEST = Duration.ofHours(1000);

    public SlaGoal {
        checkTarget(target);
    }

    public static void checkTarget(Duration target) {
        if (target.isNegative() || target.isZero() || target.compareTo(LONGEST) > 0) {
            throw new InvalidInputException("an SLA goal is between one minute and " + LONGEST.toHours() + " hours");
        }
        if (target.toSecondsPart() != 0 || target.toNanosPart() != 0) {
            throw new InvalidInputException("an SLA goal is a whole number of minutes");
        }
    }
}
