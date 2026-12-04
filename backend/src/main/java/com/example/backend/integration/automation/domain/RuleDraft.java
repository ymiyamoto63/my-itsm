package com.example.backend.integration.automation.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record RuleDraft(
        String name,
        boolean enabled,
        Trigger trigger,
        @Nullable Duration delay,
        Conditions conditions,
        List<RuleAction> actions) {

    private static final int MAX_ACTIONS = 5;
    private static final Duration LONGEST_WAIT = Duration.ofDays(30);

    public RuleDraft {
        name = Text.required(name, "name", 100);
        actions = List.copyOf(actions);
        if (actions.isEmpty() || actions.size() > MAX_ACTIONS) {
            throw new InvalidInputException("a rule needs 1 to " + MAX_ACTIONS + " actions");
        }
        if (trigger.isTimed() != (delay != null)) {
            throw new InvalidInputException("a rule waits exactly when its trigger is about time");
        }
        if (delay != null && (delay.toMinutes() < 1 || delay.compareTo(LONGEST_WAIT) > 0)) {
            throw new InvalidInputException("a rule waits from 1 minute to 30 days");
        }
    }
}
