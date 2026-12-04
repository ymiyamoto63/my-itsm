package com.example.backend.alerting.oncall.domain;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.LongStream;
import java.util.stream.Stream;

public record OnCallRotation(
        LocalDateTime firstHandoff, int shiftDays, List<UserId> members, List<OnCallOverride> overrides) {

    public static final int MAX_SHIFT_DAYS = 28;
    public static final int MAX_MEMBERS = 20;
    public static final int MAX_OVERRIDES = 50;

    public OnCallRotation {
        members = List.copyOf(members);
        overrides = List.copyOf(overrides);
        if (shiftDays < 1 || shiftDays > MAX_SHIFT_DAYS) {
            throw new InvalidInputException("a shift lasts 1 to " + MAX_SHIFT_DAYS + " days");
        }
        if (members.isEmpty() || members.size() > MAX_MEMBERS) {
            throw new InvalidInputException("a rotation has 1 to " + MAX_MEMBERS + " members");
        }
        if (new HashSet<>(members).size() != members.size()) {
            throw new InvalidInputException("a member appears in the rotation only once");
        }
        if (overrides.size() > MAX_OVERRIDES) {
            throw new InvalidInputException("a rotation has at most " + MAX_OVERRIDES + " overrides");
        }
    }

    public Optional<UserId> onCallAt(Instant at, ZoneId zone) {
        return activeOverride(at).map(OnCallOverride::user).or(() -> rotationAt(at, zone));
    }

    public List<OnCallShift> timeline(Instant from, int shifts, ZoneId zone) {
        long first = Math.max(shiftAt(from, zone), 0);
        Instant until = handoff(first + shifts, zone);
        TreeSet<Instant> boundaries = new TreeSet<>(List.of(from));
        LongStream.rangeClosed(first, first + shifts)
                .mapToObj(index -> handoff(index, zone))
                .forEach(boundaries::add);
        overrides.stream()
                .flatMap(override -> Stream.of(override.startsAt(), override.endsAt()))
                .forEach(boundaries::add);
        List<Instant> points = List.copyOf(boundaries.subSet(from, true, until, true));
        List<OnCallShift> timeline = new ArrayList<>();
        for (int i = 0; i + 1 < points.size(); i++) {
            Instant start = points.get(i);
            OnCallShift shift = new OnCallShift(
                    onCallAt(start, zone).orElse(null),
                    start,
                    points.get(i + 1),
                    activeOverride(start).isPresent());
            if (!timeline.isEmpty() && continues(timeline.getLast(), shift)) {
                OnCallShift previous = timeline.removeLast();
                shift = new OnCallShift(shift.user(), previous.startsAt(), shift.endsAt(), shift.override());
            }
            timeline.add(shift);
        }
        return timeline;
    }

    private static boolean continues(OnCallShift previous, OnCallShift next) {
        return Objects.equals(previous.user(), next.user()) && previous.override() == next.override();
    }

    private Optional<OnCallOverride> activeOverride(Instant at) {
        return overrides.stream().filter(override -> override.covers(at)).reduce((earlier, later) -> later);
    }

    private Optional<UserId> rotationAt(Instant at, ZoneId zone) {
        long index = shiftAt(at, zone);
        return index < 0 ? Optional.empty() : Optional.of(members.get((int) (index % members.size())));
    }

    private long shiftAt(Instant at, ZoneId zone) {
        LocalDateTime local = LocalDateTime.ofInstant(at, zone);
        long days = ChronoUnit.DAYS.between(firstHandoff, local);
        if (firstHandoff.plusDays(days).isAfter(local)) {
            days--;
        }
        return Math.floorDiv(days, shiftDays);
    }

    private Instant handoff(long index, ZoneId zone) {
        return firstHandoff.plusDays(index * shiftDays).atZone(zone).toInstant();
    }
}
