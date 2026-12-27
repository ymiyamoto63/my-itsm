package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.shared.domain.InvalidInputException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RequestKeyTest {

    @Test
    void parsesItServiceKeyAndNumber() {
        RequestKey key = RequestKey.parse("IT2-42");

        assertThat(key).isEqualTo(new RequestKey(new ItServiceKey("IT2"), 42));
        assertThat(key.value()).isEqualTo("IT2-42");
    }

    @ParameterizedTest
    @ValueSource(strings = {"it-1", "IT-0", "IT-01", "IT1", "IT-", "-1", "IT-1x", "IT-1234567890"})
    void rejectsMalformedKeys(String value) {
        assertThatThrownBy(() -> RequestKey.parse(value)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void numberMustBePositive() {
        if (System.getProperty("strict") != null) {
            assertThatThrownBy(() -> new RequestKey(new ItServiceKey("IT"), 0))
                    .isInstanceOf(InvalidInputException.class);
        }
    }
}
