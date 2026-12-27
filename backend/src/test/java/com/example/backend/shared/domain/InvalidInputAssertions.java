package com.example.backend.shared.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

public final class InvalidInputAssertions {

    private InvalidInputAssertions() {}

    public static void assertInvalid(Runnable construction) {
        assertThatThrownBy(construction::run).isInstanceOf(InvalidInputException.class);
    }
}
