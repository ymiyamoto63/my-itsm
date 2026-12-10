package com.example.backend.platform.organization.domain;

import com.example.backend.shared.domain.Text;

public record OrganizationName(String value) {

    public static final int LIMIT = 100;

    public OrganizationName {
        value = Text.required(value, "name", LIMIT);
    }
}
