package com.example.backend.platform.team.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.team.domain.HandledRequestType;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamDraft;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.platform.team.domain.Workload;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class TeamDirectory {

    public static final int MAX_TEAMS = 50;

    private final ItServices itServices;
    private final Teams teams;
    private final ItServiceHandlers handlers;
    private final ApplicationEventPublisher events;

    public TeamDirectory(
            ItServices itServices, Teams teams, ItServiceHandlers handlers, ApplicationEventPublisher events) {
        this.itServices = itServices;
        this.teams = teams;
        this.handlers = handlers;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Team> list(ItServiceKey key) {
        return teams.findByItService(itService(key));
    }

    @Anyone
    @Transactional(readOnly = true)
    public TeamRef inItService(ItServiceKey key, TeamId id) {
        return teams.findById(id)
                .filter(team -> team.itService().equals(key))
                .orElseThrow(() -> new InvalidInputException("the team is not in " + key.value()))
                .ref();
    }

    @AdminOnly
    @Transactional
    public Team create(ItServiceKey key, TeamDraft draft, User actor) {
        ItServiceId itService = itService(key);
        if (teams.countByItService(itService) >= MAX_TEAMS) {
            throw new InvalidInputException("a itService has at most " + MAX_TEAMS + " teams");
        }
        inDepartment(key, draft);
        Team created = teams.insert(itService, draft);
        publish(actor, key, ItServiceSetting.TEAM_CREATED, changes(null, created));
        return created;
    }

    @AdminOnly
    @Transactional
    public Team change(TeamId id, TeamDraft draft, User actor) {
        Team before = existing(id);
        inDepartment(before.itService(), draft);
        Team after = teams.update(id, draft);
        List<SettingChange> changes = changes(before, after);
        if (!changes.isEmpty()) {
            publish(actor, before.itService(), ItServiceSetting.TEAM_CHANGED, changes);
        }
        return after;
    }

    @AdminOnly
    @Transactional
    public void delete(TeamId id, User actor) {
        Team team = existing(id);
        teams.delete(id);
        publish(
                actor,
                team.itService(),
                ItServiceSetting.TEAM_DELETED,
                List.of(new SettingChange("name", team.name(), "")));
    }

    @Anyone
    @Transactional(readOnly = true)
    public Optional<TeamRef> handling(RequestTypeId type) {
        return teams.findByRequestType(type);
    }

    @Anyone
    @Transactional
    public Optional<Participant> nextAssignee(TeamId id, Workload workload, Predicate<UserId> eligible) {
        Optional<Participant> next = teams.lockRotation(id).flatMap(rotation -> rotation.next(workload, eligible));
        next.ifPresent(person -> teams.recordAssignment(id, person.id()));
        return next;
    }

    private void inDepartment(ItServiceKey key, TeamDraft draft) {
        for (UserId member : draft.members()) {
            if (!handlers.belongsToDepartmentOf(member, key)) {
                throw new InvalidInputException("team members must belong to the department of " + key.value());
            }
        }
    }

    private static List<SettingChange> changes(@Nullable Team before, Team after) {
        return SettingChange.differences(
                new SettingChange("name", before == null ? "" : before.name(), after.name()),
                new SettingChange("teamMembers", before == null ? "" : names(before), names(after)),
                new SettingChange(
                        "assignment",
                        before == null ? "" : before.assignment().name(),
                        after.assignment().name()),
                new SettingChange("requestTypes", before == null ? "" : typeNames(before), typeNames(after)));
    }

    private static String typeNames(Team team) {
        return team.requestTypes().stream().map(HandledRequestType::name).collect(Collectors.joining("、"));
    }

    private static String names(Team team) {
        return team.members().stream().map(Participant::displayName).collect(Collectors.joining("、"));
    }

    private void publish(User actor, ItServiceKey key, ItServiceSetting setting, List<SettingChange> changes) {
        events.publishEvent(new ItServiceSettingChanged(actor, key, setting, null, changes));
    }

    private Team existing(TeamId id) {
        return teams.findById(id).orElseThrow(() -> new NotFoundException("no team " + id.value()));
    }

    private ItServiceId itService(ItServiceKey key) {
        return itServices
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no itService " + key.value()))
                .id();
    }
}
