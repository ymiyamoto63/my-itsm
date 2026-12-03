package com.example.backend.operator.application;

import com.example.backend.operator.domain.Operator;

public record OperatorAccount(Operator operator, String passwordHash) {

    @Override
    public String toString() {
        return "OperatorAccount[operator=" + operator + "]";
    }
}
