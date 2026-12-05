package com.example.backend.alerting.oncall.web;

import com.example.backend.alerting.oncall.application.OnCallSchedule;
import com.example.backend.alerting.oncall.application.OnCallSchedules;
import com.example.backend.alerting.oncall.domain.OnCallPlan;
import com.example.backend.alerting.oncall.domain.OnCallRotation;
import com.example.backend.alerting.oncall.domain.OnCallShift;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support-desks/{key}/on-call")
class OnCallController {

    record OverrideBody(
            @NotNull UUID userId,
            @NotNull LocalDateTime startsAt,
            @NotNull LocalDateTime endsAt) {}

    record RotationBody(
            @NotNull LocalDateTime firstHandoff,
            int shiftDays,
            @NotNull List<UUID> memberIds,
            @NotNull List<@Valid OverrideBody> overrides) {

        OnCallPlan toPlan() {
            return new OnCallPlan(
                    firstHandoff,
                    shiftDays,
                    memberIds.stream().map(UserId::new).toList(),
                    overrides.stream()
                            .map(override -> new OnCallPlan.Cover(
                                    new UserId(override.userId()), override.startsAt(), override.endsAt()))
                            .toList());
        }
    }

    record Person(UUID id, String displayName) {}

    record OverrideResponse(Person user, LocalDateTime startsAt, LocalDateTime endsAt) {}

    record RotationResponse(
            LocalDateTime firstHandoff, int shiftDays, List<Person> members, List<OverrideResponse> overrides) {}

    record ShiftResponse(@Nullable Person user, Instant startsAt, Instant endsAt, boolean override) {}

    record ScheduleResponse(String zone, @Nullable RotationResponse rotation, List<ShiftResponse> timeline) {

        static ScheduleResponse of(OnCallSchedule schedule) {
            Map<UserId, User> people = schedule.people();
            OnCallRotation rotation = schedule.rotation();
            return new ScheduleResponse(
                    schedule.zone().getId(),
                    rotation == null
                            ? null
                            : new RotationResponse(
                                    rotation.firstHandoff(),
                                    rotation.shiftDays(),
                                    rotation.members().stream()
                                            .map(id -> person(id, people))
                                            .toList(),
                                    rotation.overrides().stream()
                                            .map(override -> new OverrideResponse(
                                                    person(override.user(), people),
                                                    LocalDateTime.ofInstant(override.startsAt(), schedule.zone()),
                                                    LocalDateTime.ofInstant(override.endsAt(), schedule.zone())))
                                            .toList()),
                    schedule.timeline().stream()
                            .map(shift -> shift(shift, people))
                            .toList());
        }

        private static ShiftResponse shift(OnCallShift shift, Map<UserId, User> people) {
            UserId user = shift.user();
            return new ShiftResponse(
                    user == null ? null : person(user, people), shift.startsAt(), shift.endsAt(), shift.override());
        }

        private static Person person(UserId id, Map<UserId, User> people) {
            return new Person(id.value(), Objects.requireNonNull(people.get(id)).displayName());
        }
    }

    private final OnCallSchedules schedules;

    OnCallController(OnCallSchedules schedules) {
        this.schedules = schedules;
    }

    @GetMapping
    ScheduleResponse get(@PathVariable String key) {
        return ScheduleResponse.of(schedules.schedule(new SupportDeskKey(key)));
    }

    @PutMapping
    ScheduleResponse save(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody RotationBody body) {
        return ScheduleResponse.of(schedules.save(new SupportDeskKey(key), body.toPlan(), signedIn.user()));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        schedules.delete(new SupportDeskKey(key), signedIn.user());
    }
}
