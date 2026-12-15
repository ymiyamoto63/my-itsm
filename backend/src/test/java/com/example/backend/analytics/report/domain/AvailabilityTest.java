package com.example.backend.analytics.report.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AvailabilityTest {

    private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant TO = FROM.plus(Duration.ofDays(1));

    @Test
    @Requirement(id = "R69-0-296")
    void overlappingOutagesCountOnceAndOnlyInsideTheWindow() {
        Availability availability = Availability.measure(
                        FROM,
                        TO,
                        List.of(
                                outage(60, 90),
                                outage(75, 105),
                                outage(80, 85),
                                outage(105, 110),
                                outage(-120, -60),
                                outage(-60, 1),
                                outage(1435, 1500),
                                outage(2000, 2100)),
                        null)
                .orElseThrow();

        assertThat(availability.measured()).isEqualTo(Duration.ofDays(1));
        assertThat(availability.down()).isEqualTo(Duration.ofMinutes(56));
        assertThat(availability.downMinutes()).isEqualTo(56);
        assertThat(availability.percent()).isEqualByComparingTo("96.111");
        assertThat(availability.met()).isNull();
    }

    @Test
    @Requirement(id = "R69-0-296")
    void thePercentIsRoundedDownSoATargetIsMetOnlyWhenReached() {
        Availability availability = Availability.measure(
                        FROM, TO, List.of(new Outage(FROM, FROM.plusSeconds(87))), target("99.9"))
                .orElseThrow();

        assertThat(availability.percent()).isEqualByComparingTo("99.899");
        assertThat(availability.downMinutes()).isEqualTo(2);
        assertThat(availability.met()).isFalse();
        assertThat(Availability.measure(FROM, TO, List.of(new Outage(FROM, FROM.plusSeconds(86))), target("99.9"))
                        .orElseThrow()
                        .met())
                .isTrue();
        assertThat(Availability.measure(FROM, TO, List.of(), target("100")).orElseThrow())
                .satisfies(full -> {
                    assertThat(full.percent()).isEqualByComparingTo("100");
                    assertThat(full.downMinutes()).isZero();
                    assertThat(full.met()).isTrue();
                });
    }

    @Test
    @Requirement(id = "R69-0-296")
    void anEmptyWindowHasNoAvailability() {
        assertThat(Availability.measure(FROM, FROM, List.of(), null)).isEmpty();
        assertThat(Availability.measure(TO, FROM, List.of(), null)).isEmpty();
        assertThat(Availability.measure(FROM, FROM.plusMillis(1), List.of(), null))
                .isPresent();
    }

    private static Outage outage(int startMinute, int endMinute) {
        return new Outage(FROM.plus(Duration.ofMinutes(startMinute)), FROM.plus(Duration.ofMinutes(endMinute)));
    }

    private static AvailabilityTarget target(String percent) {
        return new AvailabilityTarget(new BigDecimal(percent));
    }
}
