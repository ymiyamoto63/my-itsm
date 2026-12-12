package com.example.backend.alerting.oncall.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.UserId;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;

class OnCallRotationPropertyTest {

    private static final List<UserId> PEOPLE = IntStream.range(0, 6)
            .mapToObj(index -> new UserId(new UUID(0, index)))
            .toList();
    private static final LocalDateTime ORIGIN = LocalDateTime.parse("2026-01-01T00:00");
    private static final int MINUTES_IN_A_YEAR = 366 * 24 * 60;
    private static final int SIXTY_DAYS = 60 * 24 * 60;

    @Property(seed = "20261206")
    @Requirement(id = "I9", value = "当番の予定は期間を隙間も重なりもなく覆い、シフトのどの時点でもその人が当番になる")
    void theTimelineCoversTheWholeRangeWithoutGapsOrOverlaps(
            @ForAll("rotations") OnCallRotation rotation,
            @ForAll("zones") ZoneId zone,
            @ForAll @IntRange(min = -SIXTY_DAYS, max = SIXTY_DAYS) int offset,
            @ForAll @IntRange(min = 1, max = 10) int shifts) {
        Instant from = rotation.firstHandoff().atZone(zone).toInstant().plus(Duration.ofMinutes(offset));

        List<OnCallShift> timeline = rotation.timeline(from, shifts, zone);

        assertThat(timeline).isNotEmpty();
        assertThat(timeline.getFirst().startsAt()).isEqualTo(from);
        for (int i = 0; i < timeline.size(); i++) {
            OnCallShift shift = timeline.get(i);
            assertThat(shift.startsAt()).isBefore(shift.endsAt());
            if (i > 0) {
                OnCallShift previous = timeline.get(i - 1);
                assertThat(shift.startsAt()).isEqualTo(previous.endsAt());
                assertThat(Objects.equals(shift.user(), previous.user()) && shift.override() == previous.override())
                        .isFalse();
            }
        }
    }

    @Property(seed = "20261206")
    @Requirement(id = "I9")
    void everyMomentOfAShiftHasItsPersonOnCall(
            @ForAll("rotations") OnCallRotation rotation,
            @ForAll("zones") ZoneId zone,
            @ForAll @IntRange(min = -SIXTY_DAYS, max = SIXTY_DAYS) int offset,
            @ForAll @IntRange(min = 1, max = 10) int shifts) {
        Instant from = rotation.firstHandoff().atZone(zone).toInstant().plus(Duration.ofMinutes(offset));

        for (OnCallShift shift : rotation.timeline(from, shifts, zone)) {
            Instant last = shift.endsAt().minusNanos(1);
            Instant middle = shift.startsAt()
                    .plus(Duration.between(shift.startsAt(), shift.endsAt()).dividedBy(2));
            for (Instant at : List.of(shift.startsAt(), middle, last)) {
                assertThat(rotation.onCallAt(at, zone).orElse(null)).isEqualTo(shift.user());
            }
        }
    }

    @Provide
    Arbitrary<ZoneId> zones() {
        return Arbitraries.of(
                ZoneId.of("Asia/Tokyo"),
                ZoneId.of("America/New_York"),
                ZoneId.of("Europe/London"),
                ZoneId.of("Australia/Lord_Howe"));
    }

    @Provide
    Arbitrary<OnCallRotation> rotations() {
        Arbitrary<LocalDateTime> handoffs = Arbitraries.integers()
                .between(0, MINUTES_IN_A_YEAR / 15)
                .map(quarters -> ORIGIN.plusMinutes(quarters * 15L));
        Arbitrary<Integer> shiftDays = Arbitraries.integers().between(1, OnCallRotation.MAX_SHIFT_DAYS);
        Arbitrary<List<UserId>> members =
                Arbitraries.of(PEOPLE).list().uniqueElements().ofMinSize(1).ofMaxSize(4);
        return Combinators.combine(handoffs, shiftDays, members)
                .flatAs((handoff, days, people) -> overridesAround(handoff)
                        .map(overrides -> new OnCallRotation(handoff, days, people, overrides)));
    }

    private static Arbitrary<List<OnCallOverride>> overridesAround(LocalDateTime handoff) {
        Instant base = handoff.atZone(ZoneId.of("UTC")).toInstant();
        Arbitrary<Integer> starts = Arbitraries.integers().between(-SIXTY_DAYS, SIXTY_DAYS * 3);
        Arbitrary<Integer> lengths = Arbitraries.integers().between(1, 10 * 24 * 60);
        return Combinators.combine(Arbitraries.of(PEOPLE), starts, lengths)
                .as((user, start, length) -> new OnCallOverride(
                        user,
                        base.plus(Duration.ofMinutes(start)),
                        base.plus(Duration.ofMinutes(start + (long) length))))
                .list()
                .ofMaxSize(4);
    }
}
