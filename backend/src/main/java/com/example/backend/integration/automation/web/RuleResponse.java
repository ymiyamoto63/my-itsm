package com.example.backend.integration.automation.web;

import com.example.backend.integration.automation.domain.AutomationRule;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.UUID;

record RuleResponse(UUID id, @JsonUnwrapped RuleBody rule) {

    static RuleResponse of(AutomationRule rule) {
        return new RuleResponse(rule.id().value(), RuleBody.of(rule));
    }
}
