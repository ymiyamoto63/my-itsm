package com.example.backend.servicedesk.slametric.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.slametric.application.CustomSlaBook;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import com.example.backend.servicedesk.slametric.domain.SlaStart;
import com.example.backend.servicedesk.slametric.domain.SlaStop;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CustomSlaController {

    record Goal(@NotNull Priority priority, long targetMinutes) {}

    record MetricBody(
            @NotNull String name,
            @NotNull SlaStart startsOn,
            @NotNull SlaStop stopsOn,
            @NotNull Set<@NotNull StatusCategory> pausedIn,
            @NotNull List<@NotNull @Valid Goal> goals) {

        CustomSlaMetric toMetric() {
            if (goals.stream().map(Goal::priority).distinct().count() != goals.size()) {
                throw new InvalidInputException(name + " has a goal twice");
            }
            return new CustomSlaMetric(
                    name,
                    startsOn,
                    stopsOn,
                    pausedIn,
                    goals.stream()
                            .collect(Collectors.toMap(
                                    Goal::priority, goal -> Duration.ofMinutes(goal.targetMinutes()))));
        }

        static MetricBody of(CustomSlaMetric metric) {
            return new MetricBody(
                    metric.name(),
                    metric.startsOn(),
                    metric.stopsOn(),
                    new TreeSet<>(metric.pausedIn()),
                    metric.orderedGoals().stream()
                            .map(goal -> new Goal(goal.getKey(), goal.getValue().toMinutes()))
                            .toList());
        }
    }

    record MetricsBody(@NotNull List<@NotNull @Valid MetricBody> metrics) {}

    record ClockResponse(String metric, SlaClock.Phase phase, long goalMinutes, long elapsedMinutes) {

        static ClockResponse of(CustomSlaClock clock) {
            return new ClockResponse(
                    clock.metric(),
                    clock.phase(),
                    clock.goal().toMinutes(),
                    clock.elapsed().toMinutes());
        }
    }

    private final CustomSlaBook book;

    CustomSlaController(CustomSlaBook book) {
        this.book = book;
    }

    @GetMapping("/api/support-desks/{key}/sla-metrics")
    MetricsBody list(@PathVariable String key) {
        return new MetricsBody(
                book.list(new SupportDeskKey(key)).stream().map(MetricBody::of).toList());
    }

    @PutMapping("/api/support-desks/{key}/sla-metrics")
    MetricsBody replace(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody MetricsBody body) {
        return new MetricsBody(book
                .replace(
                        new SupportDeskKey(key),
                        body.metrics().stream().map(MetricBody::toMetric).toList(),
                        signedIn.user())
                .stream()
                .map(MetricBody::of)
                .toList());
    }

    @GetMapping("/api/requests/{key}/custom-sla")
    List<ClockResponse> measure(@PathVariable String key) {
        return book.measure(RequestKey.parse(key)).stream()
                .map(ClockResponse::of)
                .toList();
    }
}
