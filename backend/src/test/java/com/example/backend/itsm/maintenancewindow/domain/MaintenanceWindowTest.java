package com.example.backend.itsm.maintenancewindow.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class MaintenanceWindowTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");

    private static ZonedDateTime at(String local) {
        return ZonedDateTime.of(LocalDateTime.parse(local), TOKYO);
    }

    @Test
    @Requirement(id = "R69-0-342")
    void aWindowCoversAChangeThatStaysInsideOneOfItsOpenings() {
        MaintenanceWindow tuesday = new MaintenanceWindow(DayOfWeek.TUESDAY, LocalTime.of(1, 0), LocalTime.of(5, 0));

        assertThat(tuesday.length()).isEqualTo(Duration.ofHours(4));
        assertThat(tuesday.covers(at("2099-12-29T01:00"), at("2099-12-29T05:00")))
                .isTrue();
        assertThat(tuesday.covers(at("2099-12-29T00:59"), at("2099-12-29T02:00")))
                .isFalse();
        assertThat(tuesday.covers(at("2099-12-29T04:00"), at("2099-12-29T05:01")))
                .isFalse();
        assertThat(tuesday.covers(at("2099-12-30T01:00"), at("2099-12-30T02:00")))
                .isFalse();
        assertThat(tuesday.text()).isEqualTo("火 01:00〜05:00");
    }

    @Test
    @Requirement(id = "R69-0-342")
    void aWindowThatEndsBeforeItStartsRunsPastMidnight() {
        MaintenanceWindow saturdayNight =
                new MaintenanceWindow(DayOfWeek.SATURDAY, LocalTime.of(22, 0), LocalTime.of(6, 0));

        assertThat(saturdayNight.length()).isEqualTo(Duration.ofHours(8));
        assertThat(saturdayNight.covers(at("2099-12-26T22:00"), at("2099-12-27T06:00")))
                .isTrue();
        assertThat(saturdayNight.covers(at("2099-12-27T02:00"), at("2099-12-27T03:00")))
                .isTrue();
        assertThat(saturdayNight.covers(at("2099-12-27T05:00"), at("2099-12-27T06:01")))
                .isFalse();
        assertThat(saturdayNight.covers(at("2099-12-26T21:59"), at("2099-12-26T23:00")))
                .isFalse();
        assertThat(saturdayNight.covers(at("2099-12-28T02:00"), at("2099-12-28T03:00")))
                .isFalse();
    }
}
