package com.example.backend.servicedesk.slagoal.web;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.SlaGoal;
import com.example.backend.servicedesk.request.domain.SlaGoals;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import com.example.backend.servicedesk.slagoal.application.PlanSlaBook;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaEntry;
import com.example.backend.servicedesk.slagoal.domain.PlanSlaSettings;
import com.example.backend.servicedesk.slametric.domain.PlanMetricGoals;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PlanSlaController {

    record Goal(@NotNull SlaMetric metric, @NotNull Priority priority, long targetMinutes) {}

    record MetricGoal(@NotNull String metric, @NotNull Priority priority, long targetMinutes) {}

    record SettingsBody(
            boolean aroundTheClock,
            @NotNull List<@NotNull @Valid Goal> goals,
            @NotNull List<@NotNull @Valid MetricGoal> metricGoals) {

        PlanSlaSettings toSettings() {
            if (metricGoals.stream()
                            .map(goal -> List.of(goal.metric(), goal.priority()))
                            .distinct()
                            .count()
                    != metricGoals.size()) {
                throw new InvalidInputException("an SLA metric goal appears twice");
            }
            return new PlanSlaSettings(
                    aroundTheClock,
                    new SlaGoals(goals.stream()
                            .map(goal -> new SlaGoal(
                                    goal.metric(), goal.priority(), Duration.ofMinutes(goal.targetMinutes())))
                            .toList()),
                    new PlanMetricGoals(metricGoals.stream()
                            .collect(Collectors.groupingBy(
                                    MetricGoal::metric,
                                    Collectors.toMap(
                                            MetricGoal::priority, goal -> Duration.ofMinutes(goal.targetMinutes()))))));
        }
    }

    record EntryResponse(
            UUID planId,
            String planName,
            String serviceName,
            boolean aroundTheClock,
            List<Goal> goals,
            List<MetricGoal> metricGoals) {

        static EntryResponse of(PlanSlaEntry entry) {
            PlanSlaSettings settings = entry.settings();
            return new EntryResponse(
                    entry.plan().value(),
                    entry.planName(),
                    entry.serviceName(),
                    settings.aroundTheClock(),
                    settings.goals().goals().stream()
                            .map(goal -> new Goal(
                                    goal.metric(),
                                    goal.priority(),
                                    goal.target().toMinutes()))
                            .toList(),
                    settings.metricGoals().goals().entrySet().stream()
                            .flatMap(metric -> metric.getValue().entrySet().stream()
                                    .map(goal -> new MetricGoal(
                                            metric.getKey(),
                                            goal.getKey(),
                                            goal.getValue().toMinutes())))
                            .sorted(Comparator.comparing(MetricGoal::metric).thenComparing(MetricGoal::priority))
                            .toList());
        }
    }

    private final PlanSlaBook book;

    PlanSlaController(PlanSlaBook book) {
        this.book = book;
    }

    @GetMapping("/api/support-desks/{key}/plan-slas")
    List<EntryResponse> list(@PathVariable String key) {
        return book.of(new SupportDeskKey(key)).stream().map(EntryResponse::of).toList();
    }

    @PutMapping("/api/support-desks/{key}/plan-slas/{planId}")
    EntryResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID planId,
            @Valid @RequestBody SettingsBody body) {
        return EntryResponse.of(
                book.update(new SupportDeskKey(key), new ServicePlanId(planId), body.toSettings(), signedIn.user()));
    }
}
