package com.example.backend.servicedesk.sla.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.sla.application.SlaBook;
import com.example.backend.servicedesk.sla.domain.SlaMetric;
import com.example.backend.servicedesk.sla.domain.SlaMetricId;
import com.example.backend.servicedesk.sla.domain.SlaStart;
import com.example.backend.servicedesk.sla.domain.SlaStop;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SlaMetricController {

    record Goal(@NotNull Priority priority, long targetMinutes) {}

    record MetricBody(
            @Nullable UUID id,
            @NotNull String name,
            @NotNull SlaStart startsOn,
            @NotNull SlaStop stopsOn,
            @NotNull Set<@NotNull StatusCategory> pausedIn,
            @NotNull List<@NotNull @Valid Goal> goals) {

        SlaMetric toMetric() {
            if (goals.stream().map(Goal::priority).distinct().count() != goals.size()) {
                throw new InvalidInputException(name + " has a goal twice");
            }
            return new SlaMetric(
                    id == null ? null : new SlaMetricId(id),
                    name,
                    startsOn,
                    stopsOn,
                    pausedIn,
                    goals.stream()
                            .collect(Collectors.toMap(
                                    Goal::priority, goal -> Duration.ofMinutes(goal.targetMinutes()))));
        }

        static MetricBody of(SlaMetric metric) {
            SlaMetricId id = metric.id();
            return new MetricBody(
                    id == null ? null : id.value(),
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

    private final SlaBook book;

    SlaMetricController(SlaBook book) {
        this.book = book;
    }

    @GetMapping("/api/services/{key}/sla-metrics")
    MetricsBody list(@PathVariable String key) {
        return new MetricsBody(
                book.list(new ItServiceKey(key)).stream().map(MetricBody::of).toList());
    }

    @PutMapping("/api/services/{key}/sla-metrics")
    MetricsBody replace(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody MetricsBody body) {
        return new MetricsBody(book
                .replace(
                        new ItServiceKey(key),
                        body.metrics().stream().map(MetricBody::toMetric).toList(),
                        signedIn.user())
                .stream()
                .map(MetricBody::of)
                .toList());
    }

    @GetMapping("/api/services/{key}/request-types/{typeId}/sla-goals")
    GoalsBody typeGoals(@PathVariable String key, @PathVariable UUID typeId) {
        return new GoalsBody(GoalsBody.of(book.typeGoals(new ItServiceKey(key), new RequestTypeId(typeId))));
    }

    @PutMapping("/api/services/{key}/request-types/{typeId}/sla-goals")
    GoalsBody updateTypeGoals(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @Valid @RequestBody GoalsBody body) {
        return new GoalsBody(GoalsBody.of(book.updateTypeGoals(
                new ItServiceKey(key), new RequestTypeId(typeId), body.toGoals(), signedIn.user())));
    }
}
