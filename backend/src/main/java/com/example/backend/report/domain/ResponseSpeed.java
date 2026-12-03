package com.example.backend.report.domain;

import com.example.backend.project.domain.BusinessCalendar;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.ServiceRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record ResponseSpeed(
        int responded,
        @Nullable Long meanMinutesToRespond,
        int resolved,
        @Nullable Long meanMinutesToResolve) {

    public static ResponseSpeed of(
            List<ServiceRequest> created, Map<RequestId, List<Activity>> histories, BusinessCalendar calendar) {
        List<Duration> responses = created.stream()
                .flatMap(request -> firstResponse(request, histories.getOrDefault(request.id(), List.of()))
                        .map(at -> calendar.workingTimeBetween(request.createdAt(), at))
                        .stream())
                .toList();
        List<Duration> resolutions = created.stream()
                .filter(request -> !request.status().category().isOpen())
                .flatMap(request -> lastResolution(histories.getOrDefault(request.id(), List.of()))
                        .map(at -> calendar.workingTimeBetween(request.createdAt(), at))
                        .stream())
                .toList();
        return new ResponseSpeed(
                responses.size(), meanMinutes(responses), resolutions.size(), meanMinutes(resolutions));
    }

    private static Optional<Instant> firstResponse(ServiceRequest request, List<Activity> history) {
        return history.stream()
                .filter(activity -> activity.change() instanceof ActivityChange.Commented comment
                        && !comment.internal()
                        && activity.actor()
                                .person()
                                .filter(person -> !person.equals(request.reporter()))
                                .isPresent())
                .map(Activity::at)
                .findFirst();
    }

    private static Optional<Instant> lastResolution(List<Activity> history) {
        return history.reversed().stream()
                .filter(activity -> activity.change() instanceof ActivityChange.StatusChanged change
                        && change.from().category().isOpen()
                        && !change.to().category().isOpen())
                .map(Activity::at)
                .findFirst();
    }

    private static @Nullable Long meanMinutes(List<Duration> durations) {
        return durations.isEmpty()
                ? null
                : durations.stream()
                        .reduce(Duration.ZERO, Duration::plus)
                        .dividedBy(durations.size())
                        .toMinutes();
    }
}
