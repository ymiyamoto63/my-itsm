package com.example.backend.platform.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.InvalidInputException;
import org.junit.jupiter.api.Test;

class NewPasswordTest {

    @Test
    void needsAtLeastTenCharacters() {
        assertThat(new NewPassword("あいうえおかきくけこ").value()).hasSize(10);
        assertThatThrownBy(() -> new NewPassword("123456789"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("the password must be at least 10 characters");
    }

    @Test
    void fitsInSeventyTwoBytes() {
        assertThat(new NewPassword("あ".repeat(24)).value()).hasSize(24);
        assertThatThrownBy(() -> new NewPassword("あ".repeat(24) + "a"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("the password must be at most 72 bytes");
    }

    @Test
    void neverPrintsThePassword() {
        assertThat(new NewPassword("correct horse battery")).hasToString("NewPassword[hidden]");
    }
}
