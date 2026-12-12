package com.example.backend.integration.digest.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.function.Predicate;

public final class DigestWindow {

    public static final Duration LENGTH = Duration.ofHours(1);
    public static final LocalTime TEAM_SEND_AT = DigestSetting.DEFAULT_SEND_AT;

    private DigestWindow() {}

    public static boolean isOpen(LocalTime sendAt, LocalDateTime now, Predicate<LocalDate> workingDay) {
        long late = now.toLocalTime().toSecondOfDay() - (long) sendAt.toSecondOfDay();
        return late >= 0 && late < LENGTH.toSeconds() && workingDay.test(now.toLocalDate());
    }
}
