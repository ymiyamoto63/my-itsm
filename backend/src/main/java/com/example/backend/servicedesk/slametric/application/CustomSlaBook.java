package com.example.backend.servicedesk.slametric.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
import com.example.backend.servicedesk.slametric.domain.CustomSlaMetric;
import com.example.backend.servicedesk.slametric.domain.CustomSlaReadings;
import com.example.backend.servicedesk.slametric.domain.SlaStart;
import com.example.backend.servicedesk.slametric.domain.SlaStop;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CustomSlaBook {

    public static final int MAX_METRICS = 5;

    private final ItServices itServices;
    private final RequestChanges requests;
    private final CustomSlaMeter meter;
    private final CustomSlaMetrics metrics;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public CustomSlaBook(
            ItServices itServices,
            RequestChanges requests,
            CustomSlaMeter meter,
            CustomSlaMetrics metrics,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.requests = requests;
        this.meter = meter;
        this.metrics = metrics;
        this.events = events;
    }

    @StaffOnly
    @Transactional(readOnly = true)
    public List<CustomSlaMetric> list(ItServiceKey key) {
        return metrics.findByItService(itService(key));
    }

    @StaffOnly
    @Transactional
    public List<CustomSlaMetric> replace(ItServiceKey key, List<CustomSlaMetric> updated, User actor) {
        stewards.check(actor, key);
        if (updated.size() > MAX_METRICS) {
            throw new InvalidInputException("a itService has at most " + MAX_METRICS + " SLA metrics");
        }
        if (updated.stream().map(CustomSlaMetric::name).distinct().count() != updated.size()) {
            throw new InvalidInputException("SLA metric names must be unique");
        }
        ItServiceId itService = itService(key);
        List<CustomSlaMetric> before = metrics.findByItService(itService);
        metrics.replace(itService, updated);
        List<SettingChange> changes =
                SettingChange.differences(new SettingChange("slaMetrics", describe(before), describe(updated)));
        if (!changes.isEmpty()) {
            events.publishEvent(
                    new ItServiceSettingChanged(actor, key, ItServiceSetting.SLA_METRICS_CHANGED, null, changes));
        }
        return updated;
    }

    @Transactional(readOnly = true)
    public List<CustomSlaClock> measure(RequestKey key) {
        ServiceRequest request = requests.get(key);
        return meter.measure(List.of(request)).getOrDefault(key, List.of());
    }

    @Transactional(readOnly = true)
    public CustomSlaReadings measureAll(
            ItServiceKey key, List<ServiceRequest> found, Map<RequestId, List<Activity>> histories) {
        return meter.readings(key, found, histories);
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

    private ItServiceId itService(ItServiceKey key) {
        return itServices
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no itService " + key.value()))
                .id();
    }
}
