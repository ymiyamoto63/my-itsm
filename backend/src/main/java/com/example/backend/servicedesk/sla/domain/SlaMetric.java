package com.example.backend.servicedesk.sla.domain;

import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

public record SlaMetric(
        @Nullable SlaMetricId id,
        String name,
        SlaStart startsOn,
        SlaStop stopsOn,
        Set<StatusCategory> pausedIn,
        Map<Priority, Duration> goals) {

    public static final int NAME_LIMIT = 50;
    public static final Duration LONGEST_GOAL = Duration.ofHours(1000);

    public SlaMetric {
        name = Text.required(name, "SLA metric name", NAME_LIMIT);
        if (startsOn == SlaStart.WORK_STARTED && stopsOn == SlaStop.WORK_STARTED) {
            throw new InvalidInputException(name + " cannot start and stop when work starts");
        }
        if (pausedIn.stream().anyMatch(status -> !status.isOpen())) {
            throw new InvalidInputException(name + " can pause only in open statuses");
        }
        pausedIn = Set.copyOf(pausedIn);
        goals.values().forEach(SlaMetric::checkGoal);
        goals = Map.copyOf(goals);
    }

    public static List<SlaMetric> standard() {
        return List.of(
                new SlaMetric(
                        null,
                        "初回応答",
                        SlaStart.REQUEST_CREATED,
                        SlaStop.FIRST_REPLY,
                        Set.of(),
                        goals(
                                Duration.ofMinutes(30),
                                Duration.ofHours(1),
                                Duration.ofHours(4),
                                Duration.ofHours(8),
                                Duration.ofHours(16))),
                new SlaMetric(
                        null,
                        "解決",
                        SlaStart.REQUEST_CREATED,
                        SlaStop.RESOLVED,
                        Set.of(StatusCategory.WAITING_FOR_CUSTOMER),
                        goals(
                                Duration.ofHours(4),
                                Duration.ofHours(8),
                                Duration.ofHours(16),
                                Duration.ofHours(40),
                                Duration.ofHours(80))));
    }

    private static Map<Priority, Duration> goals(
            Duration highest, Duration high, Duration medium, Duration low, Duration lowest) {
        return Map.of(
                Priority.HIGHEST, highest,
                Priority.HIGH, high,
                Priority.MEDIUM, medium,
                Priority.LOW, low,
                Priority.LOWEST, lowest);
    }

    public static void checkGoal(Duration target) {
        if (target.isNegative() || target.isZero() || target.compareTo(LONGEST_GOAL) > 0) {
            throw new InvalidInputException(
                    "an SLA goal is between one minute and " + LONGEST_GOAL.toHours() + " hours");
        }
        if (target.toSecondsPart() != 0 || target.toNanosPart() != 0) {
            throw new InvalidInputException("an SLA goal is a whole number of minutes");
        }
    }

    public SlaMetric withGoals(Map<Priority, Duration> overrides) {
        if (overrides.isEmpty()) {
            return this;
        }
        Map<Priority, Duration> merged = new EnumMap<>(Priority.class);
        merged.putAll(goals);
        merged.putAll(overrides);
        return new SlaMetric(id, name, startsOn, stopsOn, pausedIn, merged);
    }

    public List<Map.Entry<Priority, Duration>> orderedGoals() {
        Map<Priority, Duration> ordered = new EnumMap<>(Priority.class);
        ordered.putAll(goals);
        return List.copyOf(ordered.entrySet());
    }

    private record Period(StatusCategory status, Instant from, Instant to) {}

    public Optional<SlaClock> measure(
            ServiceRequest request, List<Activity> history, BusinessCalendar calendar, Instant now) {
        Duration goal = goals.get(request.priority());
        if (goal == null) {
            return Optional.empty();
        }
        List<Period> periods = periods(request, history, now);
        Optional<Instant> started = switch (startsOn) {
            case REQUEST_CREATED -> Optional.of(request.createdAt());
            case WORK_STARTED -> entered(periods, StatusCategory.IN_PROGRESS, request.createdAt());
        };
        return started.map(start -> clock(request, history, periods, calendar, goal, start, now));
    }

    private SlaClock clock(
            ServiceRequest request,
            List<Activity> history,
            List<Period> periods,
            BusinessCalendar calendar,
            Duration goal,
            Instant start,
            Instant now) {
        Optional<Instant> stopped =
                stopsOn == SlaStop.RESOLVED ? Optional.empty() : stop(request, history, periods, start);
        Instant end = stopped.orElse(now);
        Duration elapsed = periods.stream()
                .filter(period -> counts(period.status()))
                .map(period -> between(calendar, later(period.from(), start), earlier(period.to(), end)))
                .reduce(Duration.ZERO, Duration::plus);
        StatusCategory current = request.status().category();
        SlaClock.Phase phase = stopped.isPresent() || !current.isOpen()
                ? SlaClock.Phase.STOPPED
                : counts(current) ? SlaClock.Phase.RUNNING : SlaClock.Phase.PAUSED;
        return new SlaClock(name, phase, goal, elapsed);
    }

    private Optional<Instant> stop(
            ServiceRequest request, List<Activity> history, List<Period> periods, Instant start) {
        Optional<Instant> event = switch (stopsOn) {
            case FIRST_REPLY ->
                history.stream()
                        .filter(activity -> !activity.at().isBefore(start) && isReply(request, activity))
                        .map(Activity::at)
                        .findFirst();
            case WORK_STARTED -> entered(periods, StatusCategory.IN_PROGRESS, start);
            case RESOLVED -> Optional.empty();
        };
        Optional<Instant> closed = periods.stream()
                .filter(period -> !period.status().isOpen() && !period.from().isBefore(start))
                .map(Period::from)
                .findFirst();
        return Stream.concat(event.stream(), closed.stream()).min(Instant::compareTo);
    }

    private boolean counts(StatusCategory status) {
        return status.isOpen() && !pausedIn.contains(status);
    }

    private static Duration between(BusinessCalendar calendar, Instant from, Instant to) {
        return from.isBefore(to) ? calendar.workingTimeBetween(from, to) : Duration.ZERO;
    }

    private static Instant later(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private static Instant earlier(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    private static Optional<Instant> entered(List<Period> periods, StatusCategory status, Instant notBefore) {
        return periods.stream()
                .filter(period -> period.status() == status && period.from().isAfter(notBefore))
                .map(Period::from)
                .findFirst();
    }

    private static boolean isReply(ServiceRequest request, Activity activity) {
        return activity.change() instanceof ActivityChange.Commented comment
                && comment.visibleToCustomer()
                && !comment.deleted()
                && activity.actor().isStaff()
                && !activity.actor().is(request.reporter());
    }

    private static List<Period> periods(ServiceRequest request, List<Activity> history, Instant now) {
        List<Period> periods = new ArrayList<>();
        StatusCategory status = StatusCategory.WAITING_FOR_SUPPORT;
        Instant since = request.createdAt();
        for (Activity activity : history) {
            if (activity.change() instanceof ActivityChange.StatusChanged change) {
                periods.add(new Period(status, since, activity.at()));
                status = change.to().category();
                since = activity.at();
            }
        }
        periods.add(new Period(status, since, now));
        return periods;
    }
}
