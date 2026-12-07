package com.example.backend.integration.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.NotFoundException;
import org.junit.jupiter.api.Test;

class SourceFileIdTest {

    @Test
    void isTheSha256OfTheFileInLowerCaseHex() {
        assertThat(new SourceFileId("0123456789abcdef".repeat(4)).value()).hasSize(64);
        for (String wrong :
                new String[] {"", "ab".repeat(31), "ab".repeat(33), "AB".repeat(32), "x" + "a".repeat(63)}) {
            assertThatThrownBy(() -> new SourceFileId(wrong)).isInstanceOf(NotFoundException.class);
        }
    }
}
