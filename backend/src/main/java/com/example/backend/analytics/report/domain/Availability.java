package com.example.backend.analytics.report.domain;

import com.example.backend.configuration.servicecatalog.domain.AvailabilityTarget;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record Availability(
        Duration measured, Duration down, @Nullable AvailabilityTarget target) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public static Optional<Availability> measure(
            Instant from, Instant to, List<Outage> outages, @Nullable AvailabilityTarget target) {
        if (!to.isAfter(from)) {
            return Optional.empty();
        }
        List<Outage> clipped = outages.stream()
                .map(outage -> new Outage(latest(outage.start(), from), earliest(outage.end(), to)))
                .filter(outage -> outage.end().isAfter(outage.start()))
                .sorted(Comparator.comparing(Outage::start))
                .toList();
        Duration down = Duration.ZERO;
        Instant covered = from;
        for (Outage outage : clipped) {
            Instant start = latest(outage.start(), covered);
            if (outage.end().isAfter(start)) {
                down = down.plus(Duration.between(start, outage.end()));
                covered = outage.end();
            }
        }
        return Optional.of(new Availability(Duration.between(from, to), down, target));
    }

    public BigDecimal percent() {
        BigDecimal up = BigDecimal.valueOf(measured.minus(down).toMillis());
        return up.multiply(HUNDRED)
                .divide(BigDecimal.valueOf(measured.toMillis()), AvailabilityTarget.SCALE, RoundingMode.DOWN);
    }

    public long downMinutes() {
        return Math.ceilDiv(down.toMillis(), Duration.ofMinutes(1).toMillis());
    }

    public @Nullable Boolean met() {
        return target == null ? null : percent().compareTo(target.percent()) >= 0;
    }

    private static Instant latest(Instant first, Instant second) {
        return first.isAfter(second) ? first : second;
    }

    private static Instant earliest(Instant first, Instant second) {
        return first.isBefore(second) ? first : second;
    }
}
