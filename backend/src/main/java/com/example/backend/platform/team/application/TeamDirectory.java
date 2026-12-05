package com.example.backend.platform.team.application;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.application.SupportDeskHandlers;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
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

    private final SupportDesks supportDesks;
    private final Teams teams;
    private final SupportDeskHandlers handlers;
    private final ApplicationEventPublisher events;

    public TeamDirectory(
            SupportDesks supportDesks, Teams teams, SupportDeskHandlers handlers, ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.teams = teams;
        this.handlers = handlers;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Team> list(SupportDeskKey key) {
        return teams.findBySupportDesk(supportDesk(key));
    }

    @Anyone
    @Transactional(readOnly = true)
    public TeamRef inSupportDesk(SupportDeskKey key, TeamId id) {
        return teams.findById(id)
                .filter(team -> team.supportDesk().equals(key))
                .orElseThrow(() -> new InvalidInputException("the team is not in " + key.value()))
                .ref();
    }

    @AdminOnly
    @Transactional
    public Team create(SupportDeskKey key, TeamDraft draft, User actor) {
        SupportDeskId supportDesk = supportDesk(key);
        if (teams.countBySupportDesk(supportDesk) >= MAX_TEAMS) {
            throw new InvalidInputException("a supportDesk has at most " + MAX_TEAMS + " teams");
        }
        inDepartment(key, draft);
        Team created = teams.insert(supportDesk, draft);
        publish(actor, key, SupportDeskSetting.TEAM_CREATED, changes(null, created));
        return created;
    }

    @AdminOnly
    @Transactional
    public Team change(TeamId id, TeamDraft draft, User actor) {
        Team before = existing(id);
        inDepartment(before.supportDesk(), draft);
        Team after = teams.update(id, draft);
        List<SettingChange> changes = changes(before, after);
        if (!changes.isEmpty()) {
            publish(actor, before.supportDesk(), SupportDeskSetting.TEAM_CHANGED, changes);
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
                team.supportDesk(),
                SupportDeskSetting.TEAM_DELETED,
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

    private void inDepartment(SupportDeskKey key, TeamDraft draft) {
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

    private void publish(User actor, SupportDeskKey key, SupportDeskSetting setting, List<SettingChange> changes) {
        events.publishEvent(new SupportDeskSettingChanged(actor, key, setting, null, changes));
    }

    private Team existing(TeamId id) {
        return teams.findById(id).orElseThrow(() -> new NotFoundException("no team " + id.value()));
    }

    private SupportDeskId supportDesk(SupportDeskKey key) {
        return supportDesks
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()))
                .id();
    }
}
