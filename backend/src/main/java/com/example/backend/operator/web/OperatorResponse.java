package com.example.backend.operator.web;

import com.example.backend.operator.domain.Operator;
import java.util.UUID;

record OperatorResponse(UUID id, String email, String displayName) {

    static OperatorResponse of(Operator operator) {
        return new OperatorResponse(operator.id().value(), operator.email().value(), operator.displayName());
    }
}
