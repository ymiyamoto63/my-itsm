package com.example.backend.servicedesk.requestimport.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PastDateTimeTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    @ParameterizedTest
    @Requirement(id = "R69-0-82", value = "取り込みの日時は「年/月/日」か「年-月-日」に時刻を付けても付けなくてもよく、選んだタイムゾーンで読む")
    @CsvSource({
        "2024/04/01, 2024-03-31T15:00:00Z",
        "2024-4-1, 2024-03-31T15:00:00Z",
        "2024/04/01 09:30, 2024-04-01T00:30:00Z",
        "2024-04-01T9:05:07, 2024-04-01T00:05:07Z",
        "' 2024/12/31 23:59:59 ', 2024-12-31T14:59:59Z"
    })
    void readsDatesWithOptionalTimesInTheGivenZone(String text, String expected) {
        assertThat(PastDateTime.parse(text, TOKYO)).contains(Instant.parse(expected));
    }

    @ParameterizedTest
    @Requirement(id = "R69-0-82")
    @ValueSource(
            strings = {
                "",
                "2024/04-01",
                "24/04/01",
                "2024/02/30",
                "2024/13/01",
                "2024/04/01 24:00",
                "2024/04/01 9",
                "2024/04/01 09:30:60",
                "2024年4月1日"
            })
    void rejectsAnythingElse(String text) {
        assertThat(PastDateTime.parse(text, TOKYO)).isEmpty();
    }
}
