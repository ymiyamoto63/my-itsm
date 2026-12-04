package com.example.backend.platform.identity.domain;

import java.util.Arrays;
import java.util.List;

public enum Role {
    CUSTOMER,
    AGENT,
    ADMIN;

    public boolean isStaff() {
        return this != CUSTOMER;
    }

    public static List<Role> staff() {
        return Arrays.stream(values()).filter(Role::isStaff).toList();
    }
}
