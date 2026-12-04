package com.example.backend.platform.organization.domain;

import com.example.backend.shared.domain.Text;

public record CustomerCompanyName(String value) {

    public CustomerCompanyName {
        value = Text.required(value, "name", 100);
    }
}
