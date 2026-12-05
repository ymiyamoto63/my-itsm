package com.example.backend.servicedesk.slametric.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlanMetricGoalsTest {

    @Test
    void aPlanCannotSetAMetricGoalOutsideTheAllowedTargets() {
        assertThatThrownBy(() -> new PlanMetricGoals(Map.of("作業開始まで", Map.of(Priority.MEDIUM, Duration.ZERO))))
                .isInstanceOf(InvalidInputException.class);
    }
}
