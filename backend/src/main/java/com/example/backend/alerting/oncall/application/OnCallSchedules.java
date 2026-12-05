package com.example.backend.alerting.oncall.application;

import com.example.backend.alerting.oncall.domain.OnCallOverride;
import com.example.backend.alerting.oncall.domain.OnCallPlan;
import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.alerting.oncall.domain.OnCallShift;
import com.example.backend.platform.department.application.DepartmentCalendars;
import com.example.backend.platform.department.application.DepartmentLeads;
import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceKey;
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
    private final Departments departments;
    private final DepartmentCalendars calendars;
    private final OnCallRotations rotations;
    private final Users users;
    private final ApplicationEventPublisher events;
    private final DepartmentLeads leads;

    public OnCallSchedules(
            ItServices itServices,
            Departments departments,
            DepartmentCalendars calendars,
            OnCallRotations rotations,
            Users users,
            ApplicationEventPublisher events,
            DepartmentLeads leads) {
        this.leads = leads;
        this.itServices = itServices;
        this.departments = departments;
        this.calendars = calendars;
        this.rotations = rotations;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public OnCallSchedule schedule(DepartmentId id) {
        Department department = department(id);
        return scheduleOf(
                rotations.find(department.id()).orElse(null),
                calendars.find(department.id()).zone());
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

    @StaffOnly
    @Transactional
    public OnCallSchedule save(DepartmentId id, OnCallPlan plan, User actor) {
        leads.check(actor, id);
        Department department = department(id);
        ZoneId zone = calendars.find(id).zone();
        OnCallRotation rotation = plan.in(zone);
        Map<UserId, User> people = peopleOf(rotation);
        if (!people.values().stream().allMatch(person -> person.role().isStaff())
                || people.size() != peopleIn(rotation).count()) {
            throw new InvalidInputException("only agents and admins can be on call");
        }
        if (!people.values().stream().allMatch(person -> person.role() == Role.ADMIN || belongs(department, person))) {
            throw new InvalidInputException("only staff of " + department.name() + " can be on call");
        }
        Optional<OnCallRotation> current = rotations.find(id);
        rotations.save(id, rotation);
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
            events.publishEvent(
                    new DepartmentChanged(actor, department.name(), DepartmentChanged.Kind.ON_CALL_CHANGED, changes));
        }
        return scheduleOf(rotation, zone);
    }

    @StaffOnly
    @Transactional
    public void delete(DepartmentId id, User actor) {
        leads.check(actor, id);
        Department department = department(id);
        if (!rotations.delete(id)) {
            throw new NotFoundException("no on-call rotation in " + department.name());
        }
        events.publishEvent(
                new DepartmentChanged(actor, department.name(), DepartmentChanged.Kind.ON_CALL_DELETED, List.of()));
    }

    private static boolean belongs(Department department, User person) {
        return department.members().stream()
                .anyMatch(member -> member.person().id().equals(person.id()));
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
        DepartmentId department = itServices
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no itService " + key.value()))
                .details()
                .department();
        ZoneId zone = calendars.find(department).zone();
        return rotations.find(department).flatMap(rotation -> read.apply(rotation, zone));
    }

    private Department department(DepartmentId id) {
        return departments.findById(id).orElseThrow(() -> new NotFoundException("no department " + id.value()));
    }
}
