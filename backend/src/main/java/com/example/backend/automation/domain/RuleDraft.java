package com.example.backend.automation.domain;

import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.util.List;

public record RuleDraft(
        String name, boolean enabled, Trigger trigger, Conditions conditions, List<RuleAction> actions) {

    private static final int MAX_ACTIONS = 5;

    public RuleDraft {
        name = Text.required(name, "name", 100);
        actions = List.copyOf(actions);
        if (actions.isEmpty() || actions.size() > MAX_ACTIONS) {
            throw new InvalidInputException("a rule needs 1 to " + MAX_ACTIONS + " actions");
        }
    }
}
