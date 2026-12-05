package com.example.backend.alerting.oncall.application;

import com.example.backend.alerting.oncall.domain.OnCallOverride;
import com.example.backend.alerting.oncall.domain.OnCallPlan;
import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.alerting.oncall.domain.OnCallShift;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.AgentScope;
import com.example.backend.platform.itservice.application.BusinessCalendars;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class OnCallSchedules {

    static final int SHOWN_SHIFTS = 6;

    private final ItServices itServices;
    private final BusinessCalendars calendars;
    private final OnCallRotations rotations;
    private final Users users;
    private final AgentScope scope;
    private final ApplicationEventPublisher events;

    public OnCallSchedules(
            ItServices itServices,
            BusinessCalendars calendars,
            OnCallRotations rotations,
            Users users,
            AgentScope scope,
            ApplicationEventPublisher events) {
        this.itServices = itServices;
        this.calendars = calendars;
        this.rotations = rotations;
        this.users = users;
        this.scope = scope;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public OnCallSchedule schedule(ItServiceKey key) {
        ItService itService = itService(key);
        return scheduleOf(
                rotations.find(itService.id()).orElse(null),
                calendars.find(itService.id()).zone());
    }

    @Anyone
    @Transactional(readOnly = true)
    public Optional<UserId> onCallNow(ItServiceKey key) {
        return inRotation(key, (rotation, zone) -> rotation.onCallAt(Instant.now(), zone));
    }

    @Anyone
    @Transactional(readOnly = true)
    public Optional<UserId> onCallNext(ItServiceKey key) {
        return inRotation(key, (rotation, zone) -> {
            List<OnCallShift> shifts = rotation.timeline(Instant.now(), 2, zone);
            return Optional.ofNullable(shifts.getLast().user());
        });
    }

    @AdminOnly
    @Transactional
    public OnCallSchedule save(ItServiceKey key, OnCallPlan plan, User actor) {
        ItService itService = itService(key);
        ZoneId zone = calendars.find(itService.id()).zone();
        OnCallRotation rotation = plan.in(zone);
        Map<UserId, User> people = peopleOf(rotation);
        if (!people.values().stream().allMatch(person -> person.role().isStaff())
                || people.size() != peopleIn(rotation).count()) {
            throw new InvalidInputException("only agents and admins can be on call");
        }
        if (!people.values().stream().allMatch(person -> scope.handles(person, key))) {
            throw new InvalidInputException("only staff who handle " + key.value() + " can be on call");
        }
        Optional<OnCallRotation> current = rotations.find(itService.id());
        rotations.save(itService.id(), rotation);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange(
                        "members",
                        current.map(before -> names(before.members(), peopleOf(before)))
                                .orElse(""),
                        names(rotation.members(), people)),
                new SettingChange(
                        "firstHandoff",
                        current.map(before -> before.firstHandoff().toString()).orElse(""),
                        rotation.firstHandoff().toString()),
                new SettingChange(
                        "shiftDays",
                        current.map(before -> String.valueOf(before.shiftDays()))
                                .orElse(""),
                        String.valueOf(rotation.shiftDays())),
                new SettingChange(
                        "overrides",
                        current.map(before -> String.valueOf(before.overrides().size()))
                                .orElse(""),
                        String.valueOf(rotation.overrides().size())));
        if (!changes.isEmpty()) {
            events.publishEvent(new ItServiceSettingChanged(actor, key, ItServiceSetting.ON_CALL, null, changes));
        }
        return scheduleOf(rotation, zone);
    }

    @AdminOnly
    @Transactional
    public void delete(ItServiceKey key, User actor) {
        if (!rotations.delete(itService(key).id())) {
            throw new NotFoundException("no on-call rotation in " + key.value());
        }
        events.publishEvent(new ItServiceSettingChanged(actor, key, ItServiceSetting.ON_CALL_DELETED, null, List.of()));
    }

    private OnCallSchedule scheduleOf(@Nullable OnCallRotation rotation, ZoneId zone) {
        if (rotation == null) {
            return new OnCallSchedule(null, zone, List.of(), Map.of());
        }
        return new OnCallSchedule(
                rotation, zone, rotation.timeline(Instant.now(), SHOWN_SHIFTS, zone), peopleOf(rotation));
    }

    private Map<UserId, User> peopleOf(OnCallRotation rotation) {
        Map<UserId, User> people = new LinkedHashMap<>();
        peopleIn(rotation).forEach(id -> users.findById(id).ifPresent(user -> people.put(id, user)));
        return people;
    }

    private static Stream<UserId> peopleIn(OnCallRotation rotation) {
        return Stream.concat(
                        rotation.members().stream(),
                        rotation.overrides().stream().map(OnCallOverride::user))
                .distinct();
    }

    private static String names(List<UserId> members, Map<UserId, User> people) {
        return members.stream()
                .map(id -> Objects.requireNonNull(people.get(id)).displayName())
                .collect(Collectors.joining("、"));
    }

    private Optional<UserId> inRotation(ItServiceKey key, BiFunction<OnCallRotation, ZoneId, Optional<UserId>> read) {
        ItService itService = itService(key);
        ZoneId zone = calendars.find(itService.id()).zone();
        return rotations.find(itService.id()).flatMap(rotation -> read.apply(rotation, zone));
    }

    private ItService itService(ItServiceKey key) {
        return itServices.findByKey(key).orElseThrow(() -> new NotFoundException("no itService " + key.value()));
    }
}
