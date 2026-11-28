package com.example.backend.organization.domain;

import com.example.backend.shared.domain.Text;

public record OrganizationName(String value) {

    public OrganizationName {
        value = Text.required(value, "name", 100);
    }
}
