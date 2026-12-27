package com.example.backend.alerting.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class EscalationRulesTest {

    @Test
    @Requirement(id = "R69-0-274")
    void aStepWaitsBetweenOneMinuteAndOneDay() {
        assertThat(new EscalationStep(1, EscalationTarget.ADMINS, null).afterMinutes())
                .isEqualTo(1);
        assertThat(new EscalationStep(EscalationStep.MAX_MINUTES, EscalationTarget.ADMINS, null).afterMinutes())
                .isEqualTo(1440);
    }

    @Test
    @Requirement(id = "R69-0-274")
    void aStepCannotWaitLessThanOneMinuteOrMoreThanOneDay() {
        assertThatThrownBy(() -> new EscalationStep(0, EscalationTarget.ADMINS, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new EscalationStep(EscalationStep.MAX_MINUTES + 1, EscalationTarget.ADMINS, null))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-274")
    void aPersonIsNamedOnlyByAStepToAPerson() {
        UserId someone = new UserId(UUID.randomUUID());

        assertThat(new EscalationStep(5, EscalationTarget.USER, someone).user()).isEqualTo(someone);
        assertThatThrownBy(() -> new EscalationStep(5, EscalationTarget.USER, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new EscalationStep(5, EscalationTarget.NEXT_ON_CALL, someone))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @Requirement(id = "R69-0-274")
    void aPolicyHasAtMostFiveStepsThatEachWaitLonger() {
        assertThat(new EscalationPolicy(steps(EscalationPolicy.MAX_STEPS)).steps())
                .hasSize(5);
        assertThatThrownBy(() -> new EscalationPolicy(steps(EscalationPolicy.MAX_STEPS + 1)))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new EscalationPolicy(List.of(
                        new EscalationStep(5, EscalationTarget.ADMINS, null),
                        new EscalationStep(5, EscalationTarget.ADMINS, null))))
                .isInstanceOf(InvalidInputException.class);
    }

    private static List<EscalationStep> steps(int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(minutes -> new EscalationStep(minutes, EscalationTarget.ADMINS, null))
                .toList();
    }
}
