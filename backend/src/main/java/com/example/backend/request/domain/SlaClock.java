package com.example.backend.request.domain;

import com.example.backend.project.domain.BusinessCalendar;
import com.example.backend.workflow.domain.StatusCategory;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public record SlaClock(SlaMetric metric, Phase phase, Duration goal, Duration elapsed) {

    public enum Phase {
        RUNNING,
        PAUSED,
        STOPPED
    }

    public Duration remaining() {
        return goal.minus(elapsed);
    }

    public boolean isBreached() {
        return elapsed.compareTo(goal) > 0;
    }

    private record Period(StatusCategory status, Instant from, Instant to) {}

    public static List<SlaClock> measure(
            ServiceRequest request, List<Activity> history, SlaGoals goals, BusinessCalendar calendar, Instant now) {
        List<Period> periods = periods(request, history, now);
        return Arrays.stream(SlaMetric.values())
                .flatMap(metric -> goals.targetFor(metric, request.priority()).stream()
                        .map(goal -> switch (metric) {
                            case FIRST_RESPONSE -> firstResponse(request, history, periods, calendar, goal, now);
                            case RESOLUTION -> resolution(request, periods, calendar, goal);
                        }))
                .toList();
    }

    private static SlaClock firstResponse(
            ServiceRequest request,
            List<Activity> history,
            List<Period> periods,
            BusinessCalendar calendar,
            Duration goal,
            Instant now) {
        Optional<Instant> responded = history.stream()
                .filter(activity -> isResponse(request, activity))
                .map(Activity::at)
                .findFirst();
        Optional<Instant> closed = periods.stream()
                .filter(period -> !period.status().isOpen())
                .map(Period::from)
                .findFirst();
        Optional<Instant> stopped =
                Stream.concat(responded.stream(), closed.stream()).min(Comparator.naturalOrder());
        return new SlaClock(
                SlaMetric.FIRST_RESPONSE,
                stopped.isPresent() ? Phase.STOPPED : Phase.RUNNING,
                goal,
                calendar.workingTimeBetween(request.createdAt(), stopped.orElse(now)));
    }

    private static boolean isResponse(ServiceRequest request, Activity activity) {
        return activity.change() instanceof ActivityChange.Commented comment
                && !comment.internal()
                && activity.actor()
                        .person()
                        .filter(person -> !person.equals(request.reporter()))
                        .isPresent();
    }

    private static SlaClock resolution(
            ServiceRequest request, List<Period> periods, BusinessCalendar calendar, Duration goal) {
        Duration elapsed = periods.stream()
                .filter(period -> countsTowardResolution(period.status()))
                .map(period -> calendar.workingTimeBetween(period.from(), period.to()))
                .reduce(Duration.ZERO, Duration::plus);
        StatusCategory current = request.status().category();
        Phase phase = countsTowardResolution(current) ? Phase.RUNNING : current.isOpen() ? Phase.PAUSED : Phase.STOPPED;
        return new SlaClock(SlaMetric.RESOLUTION, phase, goal, elapsed);
    }

    private static boolean countsTowardResolution(StatusCategory status) {
        return status.isOpen() && status != StatusCategory.WAITING_FOR_CUSTOMER;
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
