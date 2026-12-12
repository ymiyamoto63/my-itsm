package com.example.backend.integration.digest.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.shared.domain.InvalidInputException;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class DigestSettingTest {

    @Test
    void aDigestIncludesAtLeastOneKindAndIsSentOnTheMinute() {
        LocalTime at = LocalTime.of(8, 30);
        assertThatThrownBy(() -> new DigestSetting(at, false, false, false)).isInstanceOf(InvalidInputException.class);
        assertThat(new DigestSetting(at.plusSeconds(59), true, false, false).sendAt())
                .isEqualTo(at);
        assertThat(new DigestSetting(at, false, true, false).teamUnassigned()).isTrue();
        assertThat(new DigestSetting(at, false, false, true).sla()).isTrue();
    }
}
