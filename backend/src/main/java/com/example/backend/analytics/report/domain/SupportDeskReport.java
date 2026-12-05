package com.example.backend.analytics.report.domain;

import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.supportdesk.domain.BusinessCalendar;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaMetric;
import com.example.backend.servicedesk.satisfaction.domain.Satisfaction;
import com.example.backend.servicedesk.slametric.domain.CustomSlaClock;
import com.example.backend.servicedesk.slametric.domain.CustomSlaReadings;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

public record SupportDeskReport(
        List<Day> days,
        List<SlaResult> sla,
        List<CustomSlaResult> customSla,
        ResponseSpeed speed,
        FirstContact firstContact,
        ChangeOutcome changes,
        List<Integer> ratings,
        List<AssigneeCount> byAssignee,
        List<CategoryCount> byWorkCategory,
        List<TypeCount> byRequestType) {

    public record Day(LocalDate date, int created, int resolved) {}

    public record SlaResult(SlaMetric metric, int met, int breached) {}

    public record CustomSlaResult(String metric, int met, int breached) {}

    public record AssigneeCount(@Nullable Participant assignee, int total, int open) {}

    public record CategoryCount(WorkCategory category, int total) {}

    public record TypeCount(String name, int total) {}

    public SupportDeskReport {
        days = List.copyOf(days);
        sla = List.copyOf(sla);
        customSla = List.copyOf(customSla);
        ratings = List.copyOf(ratings);
        byAssignee = List.copyOf(byAssignee);
        byWorkCategory = List.copyOf(byWorkCategory);
        byRequestType = List.copyOf(byRequestType);
    }

    public static SupportDeskReport of(
            ReportPeriod period,
            BusinessCalendar calendar,
            List<ServiceRequest> requests,
            Map<RequestId, List<Activity>> histories,
            Map<RequestKey, List<SlaClock>> clocks,
            CustomSlaReadings customClocks,
            Map<RequestId, ChangeResult> changeResults,
            Map<RequestId, Satisfaction> satisfactions) {
        ZoneId zone = calendar.zone();
        Instant start = period.start(zone);
        Instant end = period.end(zone);
        List<ServiceRequest> created = requests.stream()
                .filter(request -> within(request.createdAt(), start, end))
                .toList();
        Map<LocalDate, Long> createdOn =
                countByDate(created.stream().map(ServiceRequest::createdAt).toList(), zone);
        List<Instant> resolutions = requests.stream()
                .flatMap(request -> histories.getOrDefault(request.id(), List.of()).stream())
                .filter(SupportDeskReport::isResolution)
                .map(Activity::at)
                .toList();
        Map<LocalDate, Long> resolvedOn = countByDate(resolutions, zone);
        return new SupportDeskReport(
                period.days().stream()
                        .map(date -> new Day(
                                date,
                                createdOn.getOrDefault(date, 0L).intValue(),
                                resolvedOn.getOrDefault(date, 0L).intValue()))
                        .toList(),
                slaOf(created, clocks),
                customSlaOf(created, customClocks),
                ResponseSpeed.of(created, histories, calendar),
                FirstContact.of(created, histories),
                ChangeOutcome.of(created, changeResults),
                ratingsOf(created, satisfactions),
                byAssignee(created),
                byWorkCategory(created),
                byRequestType(created));
    }

    private static boolean within(Instant at, Instant start, Instant end) {
        return !at.isBefore(start) && at.isBefore(end);
    }

    private static boolean isResolution(Activity activity) {
        return activity.change() instanceof ActivityChange.StatusChanged change
                && change.from().category().isOpen()
                && !change.to().category().isOpen();
    }

    private static Map<LocalDate, Long> countByDate(List<Instant> instants, ZoneId zone) {
        return instants.stream()
                .collect(Collectors.groupingBy(at -> LocalDate.ofInstant(at, zone), Collectors.counting()));
    }

    private static List<SlaResult> slaOf(List<ServiceRequest> created, Map<RequestKey, List<SlaClock>> clocks) {
        List<SlaClock> measured = created.stream()
                .flatMap(request -> clocks.getOrDefault(request.key(), List.of()).stream())
                .toList();
        return Arrays.stream(SlaMetric.values())
                .map(metric -> {
                    List<SlaClock> ofMetric = measured.stream()
                            .filter(clock -> clock.metric() == metric)
                            .toList();
                    int breached =
                            (int) ofMetric.stream().filter(SlaClock::isBreached).count();
                    int met = (int) ofMetric.stream()
                            .filter(clock -> clock.phase() == SlaClock.Phase.STOPPED && !clock.isBreached())
                            .count();
                    return new SlaResult(metric, met, breached);
                })
                .toList();
    }

    private static List<CustomSlaResult> customSlaOf(List<ServiceRequest> created, CustomSlaReadings readings) {
        List<CustomSlaClock> measured = created.stream()
                .flatMap(request -> readings.of(request.key()).stream())
                .toList();
        return readings.metrics().stream()
                .map(metric -> {
                    List<CustomSlaClock> ofMetric = measured.stream()
                            .filter(clock -> clock.metric().equals(metric))
                            .toList();
                    return new CustomSlaResult(
                            metric,
                            (int) ofMetric.stream()
                                    .filter(CustomSlaClock::isMet)
                                    .count(),
                            (int) ofMetric.stream()
                                    .filter(CustomSlaClock::isBreached)
                                    .count());
                })
                .toList();
    }

    private static List<Integer> ratingsOf(List<ServiceRequest> created, Map<RequestId, Satisfaction> satisfactions) {
        Map<Integer, Long> counts = created.stream()
                .flatMap(request -> Optional.ofNullable(satisfactions.get(request.id())).stream())
                .collect(Collectors.groupingBy(Satisfaction::rating, Collectors.counting()));
        return IntStream.rangeClosed(Satisfaction.LOWEST, Satisfaction.HIGHEST)
                .mapToObj(rating -> counts.getOrDefault(rating, 0L).intValue())
                .toList();
    }

    private static List<AssigneeCount> byAssignee(List<ServiceRequest> created) {
        Map<Optional<Participant>, List<ServiceRequest>> grouped = created.stream()
                .collect(Collectors.groupingBy(
                        request -> Optional.ofNullable(request.assignee()), LinkedHashMap::new, Collectors.toList()));
        return grouped.entrySet().stream()
                .map(entry -> new AssigneeCount(
                        entry.getKey().orElse(null), entry.getValue().size(), (int) entry.getValue().stream()
                                .filter(request -> request.status().category().isOpen())
                                .count()))
                .sorted(Comparator.comparingInt(AssigneeCount::total).reversed())
                .toList();
    }

    private static List<CategoryCount> byWorkCategory(List<ServiceRequest> created) {
        return created.stream()
                .collect(Collectors.groupingBy(
                        ServiceRequest::workCategory, () -> new EnumMap<>(WorkCategory.class), Collectors.counting()))
                .entrySet()
                .stream()
                .map(entry -> new CategoryCount(entry.getKey(), entry.getValue().intValue()))
                .toList();
    }

    private static List<TypeCount> byRequestType(List<ServiceRequest> created) {
        return created.stream()
                .collect(Collectors.groupingBy(ServiceRequest::requestTypeName, Collectors.counting()))
                .entrySet()
                .stream()
                .map(entry -> new TypeCount(entry.getKey(), entry.getValue().intValue()))
                .sorted(Comparator.comparingInt(TypeCount::total).reversed().thenComparing(TypeCount::name))
                .toList();
    }
}
