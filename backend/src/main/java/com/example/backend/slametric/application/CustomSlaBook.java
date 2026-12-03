package com.example.backend.slametric.application;

import com.example.backend.identity.domain.User;
import com.example.backend.project.application.BusinessCalendars;
import com.example.backend.project.application.ServiceProjects;
import com.example.backend.project.domain.BusinessCalendar;
import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.ProjectSetting;
import com.example.backend.project.domain.ProjectSettingChanged;
import com.example.backend.request.application.RequestActivities;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.slametric.domain.CustomSlaClock;
import com.example.backend.slametric.domain.CustomSlaMetric;
import com.example.backend.slametric.domain.CustomSlaReadings;
import com.example.backend.slametric.domain.SlaStart;
import com.example.backend.slametric.domain.SlaStop;
import com.example.backend.workflow.domain.StatusCategory;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CustomSlaBook {

    public static final int MAX_METRICS = 5;

    private final ServiceProjects projects;
    private final BusinessCalendars calendars;
    private final RequestChanges requests;
    private final RequestActivities activities;
    private final CustomSlaMetrics metrics;
    private final ApplicationEventPublisher events;

    public CustomSlaBook(
            ServiceProjects projects,
            BusinessCalendars calendars,
            RequestChanges requests,
            RequestActivities activities,
            CustomSlaMetrics metrics,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.calendars = calendars;
        this.requests = requests;
        this.activities = activities;
        this.metrics = metrics;
        this.events = events;
    }

    @AdminOnly
    @Transactional(readOnly = true)
    public List<CustomSlaMetric> list(ProjectKey key) {
        return metrics.findByProject(project(key));
    }

    @AdminOnly
    @Transactional
    public List<CustomSlaMetric> replace(ProjectKey key, List<CustomSlaMetric> updated, User actor) {
        if (updated.size() > MAX_METRICS) {
            throw new InvalidInputException("a project has at most " + MAX_METRICS + " SLA metrics");
        }
        if (updated.stream().map(CustomSlaMetric::name).distinct().count() != updated.size()) {
            throw new InvalidInputException("SLA metric names must be unique");
        }
        ProjectId project = project(key);
        List<CustomSlaMetric> before = metrics.findByProject(project);
        metrics.replace(project, updated);
        List<SettingChange> changes =
                SettingChange.differences(new SettingChange("slaMetrics", describe(before), describe(updated)));
        if (!changes.isEmpty()) {
            events.publishEvent(
                    new ProjectSettingChanged(actor, key, ProjectSetting.SLA_METRICS_CHANGED, null, changes));
        }
        return updated;
    }

    @Transactional(readOnly = true)
    public List<CustomSlaClock> measure(RequestKey key) {
        ServiceRequest request = requests.get(key);
        ProjectId project = project(key.project());
        List<Activity> history = activities.findByRequest(request.id());
        BusinessCalendar calendar = calendars.find(project);
        Instant now = Instant.now();
        return metrics.findByProject(project).stream()
                .map(metric -> metric.measure(request, history, calendar, now))
                .flatMap(Optional::stream)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomSlaReadings measureAll(
            ProjectKey key, List<ServiceRequest> found, Map<RequestId, List<Activity>> histories) {
        ProjectId project = project(key);
        List<CustomSlaMetric> defined = metrics.findByProject(project);
        BusinessCalendar calendar = calendars.find(project);
        Instant now = Instant.now();
        return new CustomSlaReadings(
                defined.stream().map(CustomSlaMetric::name).toList(),
                found.stream()
                        .collect(Collectors.toMap(
                                ServiceRequest::key,
                                request -> defined.stream()
                                        .map(metric -> metric.measure(
                                                request,
                                                histories.getOrDefault(request.id(), List.of()),
                                                calendar,
                                                now))
                                        .flatMap(Optional::stream)
                                        .toList())));
    }

    private static String describe(List<CustomSlaMetric> list) {
        return list.stream().map(CustomSlaBook::describe).collect(Collectors.joining("、"));
    }

    private static String describe(CustomSlaMetric metric) {
        String paused = metric.pausedIn().stream()
                .sorted()
                .map(CustomSlaBook::statusName)
                .collect(Collectors.joining(" / "));
        String goals = metric.orderedGoals().stream()
                .map(goal -> goal.getKey().name() + " " + goal.getValue().toMinutes() + " 分")
                .collect(Collectors.joining(" / "));
        return metric.name() + "（開始: " + startName(metric.startsOn()) + "、停止: " + stopName(metric.stopsOn()) + "、一時停止: "
                + (paused.isEmpty() ? "なし" : paused) + "、目標: " + goals + "）";
    }

    private static String startName(SlaStart start) {
        return switch (start) {
            case REQUEST_CREATED -> "依頼の作成";
            case WORK_STARTED -> "作業の開始";
        };
    }

    private static String stopName(SlaStop stop) {
        return switch (stop) {
            case FIRST_REPLY -> "最初の返信";
            case WORK_STARTED -> "作業の開始";
            case RESOLVED -> "解決";
        };
    }

    private static String statusName(StatusCategory status) {
        return switch (status) {
            case WAITING_FOR_SUPPORT -> "サポート待ち";
            case IN_PROGRESS -> "対応中";
            case WAITING_FOR_CUSTOMER -> "お客様の返信待ち";
            case RESOLVED -> "解決済み";
            case CLOSED -> "完了";
        };
    }

    private ProjectId project(ProjectKey key) {
        return projects.findByKey(key)
                .orElseThrow(() -> new NotFoundException("no project " + key.value()))
                .id();
    }
}
