package com.example.backend.platform.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.shared.domain.InvalidInputException;
import org.junit.jupiter.api.Test;

class NewPasswordTest {

    @Test
    @Requirement(id = "R69-0-157", value = "パスワードは 10 文字以上で 72 バイトまで")
    void needsAtLeastTenCharacters() {
        assertThat(new NewPassword("あいうえおかきくけこ").value()).hasSize(10);
        assertThatThrownBy(() -> new NewPassword("123456789"))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("the password must be at least 10 characters");
    }

    @Test
    @Requirement(id = "R69-0-157")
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
