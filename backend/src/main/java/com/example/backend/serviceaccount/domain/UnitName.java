package com.example.backend.serviceaccount.domain;

import com.example.backend.shared.domain.Text;

public record UnitName(String value) {

    public UnitName {
        value = Text.required(value, "name", 100);
    }
}
