package com.example.backend.integration.automation.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record RuleDraft(
        String name,
        boolean enabled,
        Trigger trigger,
        @Nullable Delay delay,
        Conditions conditions,
        List<RuleAction> actions) {

    private static final int MAX_ACTIONS = 5;

    public RuleDraft {
        name = Text.required(name, "name", 100);
        actions = List.copyOf(actions);
        if (actions.isEmpty() || actions.size() > MAX_ACTIONS) {
            throw new InvalidInputException("a rule needs 1 to " + MAX_ACTIONS + " actions");
        }
        if (trigger.isTimed() != (delay != null)) {
            throw new InvalidInputException("a rule waits exactly when its trigger is about time");
        }
        if (trigger == Trigger.SLA_NEARLY_BREACHED && !(delay instanceof Delay.Elapsed)) {
            throw new InvalidInputException("a rule waits for an SLA in plain hours");
        }
    }
}
