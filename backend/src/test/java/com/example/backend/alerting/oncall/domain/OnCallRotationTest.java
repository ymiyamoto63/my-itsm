package com.example.backend.alerting.oncall.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class OnCallRotationTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final UserId ANN = user();
    private static final UserId BEN = user();
    private static final UserId CAT = user();
    private static final LocalDateTime MONDAY_9 = LocalDateTime.parse("2026-11-30T09:00");

    private static UserId user() {
        return new UserId(UUID.randomUUID());
    }

    private static Instant tokyo(String local) {
        return LocalDateTime.parse(local).atZone(TOKYO).toInstant();
    }

    private static OnCallRotation rotation(int shiftDays, List<OnCallOverride> overrides) {
        return new OnCallRotation(MONDAY_9, shiftDays, List.of(ANN, BEN, CAT), overrides);
    }

    @Test
    @Requirement(id = "R69-0-275", value = "当番は、最初の交代の日時から 1〜28 日ごとに 1〜20 人のメンバーの順に回り、代わりの当番 (50 件まで) の期間はその人が当番になる")
    void membersTakeTurnsFromTheFirstHandoff() {
        OnCallRotation weekly = rotation(7, List.of());

        assertThat(weekly.onCallAt(tokyo("2026-11-30T08:59"), TOKYO)).isEmpty();
        assertThat(weekly.onCallAt(tokyo("2026-11-30T09:00"), TOKYO)).contains(ANN);
        assertThat(weekly.onCallAt(tokyo("2026-12-07T08:59"), TOKYO)).contains(ANN);
        assertThat(weekly.onCallAt(tokyo("2026-12-07T09:00"), TOKYO)).contains(BEN);
        assertThat(weekly.onCallAt(tokyo("2026-12-14T09:00"), TOKYO)).contains(CAT);
        assertThat(weekly.onCallAt(tokyo("2026-12-21T09:00"), TOKYO)).contains(ANN);
        assertThat(weekly.onCallAt(tokyo("2026-11-29T09:00"), TOKYO)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-275")
    void handoffsKeepTheLocalTimeAcrossDaylightSaving() {
        OnCallRotation daily =
                new OnCallRotation(LocalDateTime.parse("2027-03-13T09:00"), 1, List.of(ANN, BEN), List.of());
        Instant afterTheClocksMove =
                LocalDateTime.parse("2027-03-14T09:00").atZone(NEW_YORK).toInstant();

        assertThat(daily.onCallAt(afterTheClocksMove.minusSeconds(1), NEW_YORK)).contains(ANN);
        assertThat(daily.onCallAt(afterTheClocksMove, NEW_YORK)).contains(BEN);
    }

    @Test
    @Requirement(id = "R69-0-275")
    void theLatestOverrideCoveringAMomentWins() {
        OnCallRotation withOverrides = rotation(
                7,
                List.of(
                        new OnCallOverride(CAT, tokyo("2026-12-01T00:00"), tokyo("2026-12-03T00:00")),
                        new OnCallOverride(BEN, tokyo("2026-12-02T00:00"), tokyo("2026-12-02T12:00"))));

        assertThat(withOverrides.onCallAt(tokyo("2026-11-30T23:59"), TOKYO)).contains(ANN);
        assertThat(withOverrides.onCallAt(tokyo("2026-12-01T00:00"), TOKYO)).contains(CAT);
        assertThat(withOverrides.onCallAt(tokyo("2026-12-02T06:00"), TOKYO)).contains(BEN);
        assertThat(withOverrides.onCallAt(tokyo("2026-12-02T12:00"), TOKYO)).contains(CAT);
        assertThat(withOverrides.onCallAt(tokyo("2026-12-03T00:00"), TOKYO)).contains(ANN);
        assertThat(withOverrides.onCallAt(tokyo("2026-11-29T00:00"), TOKYO)).isEmpty();
    }

    @Test
    @Requirement(id = "R69-0-276")
    void theTimelineShowsWhoIsOnCallFromNowWithOverridesInPlace() {
        OnCallRotation withOverride = rotation(
                1,
                List.of(
                        new OnCallOverride(CAT, tokyo("2026-12-01T12:00"), tokyo("2026-12-01T15:00")),
                        new OnCallOverride(ANN, tokyo("2026-11-01T00:00"), tokyo("2026-11-02T00:00")),
                        new OnCallOverride(ANN, tokyo("2027-01-01T00:00"), tokyo("2027-01-02T00:00"))));

        assertThat(withOverride.timeline(tokyo("2026-12-01T10:00"), 2, TOKYO))
                .containsExactly(
                        new OnCallShift(BEN, tokyo("2026-12-01T10:00"), tokyo("2026-12-01T12:00"), false),
                        new OnCallShift(CAT, tokyo("2026-12-01T12:00"), tokyo("2026-12-01T15:00"), true),
                        new OnCallShift(BEN, tokyo("2026-12-01T15:00"), tokyo("2026-12-02T09:00"), false),
                        new OnCallShift(CAT, tokyo("2026-12-02T09:00"), tokyo("2026-12-03T09:00"), false));
    }

    @Test
    void theTimelineBeforeTheFirstHandoffStartsWithNobody() {
        assertThat(rotation(7, List.of()).timeline(tokyo("2026-11-29T09:00"), 1, TOKYO))
                .containsExactly(
                        new OnCallShift(null, tokyo("2026-11-29T09:00"), tokyo("2026-11-30T09:00"), false),
                        new OnCallShift(ANN, tokyo("2026-11-30T09:00"), tokyo("2026-12-07T09:00"), false));
    }

    @Test
    void consecutiveShiftsOfTheSamePersonBecomeOne() {
        OnCallRotation alone = new OnCallRotation(
                MONDAY_9,
                1,
                List.of(ANN),
                List.of(new OnCallOverride(ANN, tokyo("2026-12-02T09:00"), tokyo("2026-12-03T09:00"))));

        assertThat(alone.timeline(tokyo("2026-11-30T09:00"), 3, TOKYO))
                .containsExactly(
                        new OnCallShift(ANN, tokyo("2026-11-30T09:00"), tokyo("2026-12-02T09:00"), false),
                        new OnCallShift(ANN, tokyo("2026-12-02T09:00"), tokyo("2026-12-03T09:00"), true));
    }

    @Test
    @Requirement(id = "R69-0-275")
    void aRotationHasLimits() {
        List<UserId> many = IntStream.range(0, OnCallRotation.MAX_MEMBERS + 1)
                .mapToObj(n -> user())
                .toList();
        OnCallOverride override = new OnCallOverride(ANN, tokyo("2026-12-01T00:00"), tokyo("2026-12-02T00:00"));

        assertThatThrownBy(() -> rotation(0, List.of())).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> rotation(OnCallRotation.MAX_SHIFT_DAYS + 1, List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThat(rotation(OnCallRotation.MAX_SHIFT_DAYS, List.of()).shiftDays())
                .isEqualTo(28);
        assertThat(rotation(1, Collections.nCopies(OnCallRotation.MAX_OVERRIDES, override))
                        .overrides())
                .hasSize(50);
        assertThatThrownBy(() -> rotation(1, Collections.nCopies(OnCallRotation.MAX_OVERRIDES + 1, override)))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new OnCallRotation(MONDAY_9, 1, List.of(), List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new OnCallRotation(MONDAY_9, 1, many, List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThat(new OnCallRotation(MONDAY_9, 1, many.subList(0, 20), List.of()).members())
                .hasSize(20);
        assertThatThrownBy(() -> new OnCallRotation(MONDAY_9, 1, List.of(ANN, ANN), List.of()))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new OnCallOverride(ANN, tokyo("2026-12-01T00:00"), tokyo("2026-12-01T00:00")))
                .isInstanceOf(InvalidInputException.class);
    }
}
