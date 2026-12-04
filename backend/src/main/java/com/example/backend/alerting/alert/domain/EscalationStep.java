package com.example.backend.alerting.alert.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import org.jspecify.annotations.Nullable;

public record EscalationStep(
        int afterMinutes, EscalationTarget target, @Nullable UserId user) {

    public static final int MAX_MINUTES = 1440;

    public EscalationStep {
        if (afterMinutes < 1 || afterMinutes > MAX_MINUTES) {
            throw new InvalidInputException("an escalation waits 1 to " + MAX_MINUTES + " minutes");
        }
        if ((target == EscalationTarget.USER) != (user != null)) {
            throw new InvalidInputException("only an escalation to a person names that person");
        }
    }
}
