package com.example.backend.platform.team.application;

import com.example.backend.platform.department.application.DepartmentLeads;
import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamDraft;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.platform.team.domain.Workload;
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
    private final Departments departments;
    private final Teams teams;
    private final ApplicationEventPublisher events;
    private final DepartmentLeads leads;

    public TeamDirectory(
            ItServices itServices,
            Departments departments,
            Teams teams,
            ApplicationEventPublisher events,
            DepartmentLeads leads) {
        this.leads = leads;
        this.itServices = itServices;
        this.departments = departments;
        this.teams = teams;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Team> list(ItServiceKey key) {
        return teams.findByDepartment(departmentOf(key));
    }

    @Transactional(readOnly = true)
    public List<Team> listOf(DepartmentId department) {
        return teams.findByDepartment(department(department).id());
    }

    @Anyone
    @Transactional(readOnly = true)
    public TeamRef inItService(ItServiceKey key, TeamId id) {
        DepartmentId department = departmentOf(key);
        return teams.findById(id)
                .filter(team -> team.department().equals(department))
                .orElseThrow(() -> new InvalidInputException("the team does not handle " + key.value()))
                .ref();
    }

    @StaffOnly
    @Transactional
    public Team create(DepartmentId id, TeamDraft draft, User actor) {
        leads.check(actor, id);
        Department department = department(id);
        if (teams.countByDepartment(id) >= MAX_TEAMS) {
            throw new InvalidInputException("a department has at most " + MAX_TEAMS + " teams");
        }
        inDepartment(department, draft);
        Team created = teams.insert(id, draft);
        publish(actor, department, DepartmentChanged.Kind.TEAM_CREATED, changes(null, created));
        return created;
    }

    @StaffOnly
    @Transactional
    public Team change(TeamId id, TeamDraft draft, User actor) {
        Team before = existing(id);
        leads.check(actor, before.department());
        Department department = department(before.department());
        inDepartment(department, draft);
        Team after = teams.update(id, draft);
        List<SettingChange> changes = changes(before, after);
        if (!changes.isEmpty()) {
            publish(actor, department, DepartmentChanged.Kind.TEAM_CHANGED, changes);
        }
        return after;
    }

    @StaffOnly
    @Transactional
    public void delete(TeamId id, User actor) {
        Team team = existing(id);
        leads.check(actor, team.department());
        teams.delete(id);
        publish(
                actor,
                department(team.department()),
                DepartmentChanged.Kind.TEAM_DELETED,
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

    private static void inDepartment(Department department, TeamDraft draft) {
        for (UserId member : draft.members()) {
            if (department.members().stream().noneMatch(m -> m.person().id().equals(member))) {
                throw new InvalidInputException("team members must belong to " + department.name());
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
        return team.requestTypes().stream()
                .map(type -> type.itServiceName() + ": " + type.name())
                .collect(Collectors.joining("、"));
    }

    private static String names(Team team) {
        return team.members().stream().map(Participant::displayName).collect(Collectors.joining("、"));
    }

    private void publish(User actor, Department department, DepartmentChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new DepartmentChanged(actor, department.name(), kind, changes));
    }

    private Team existing(TeamId id) {
        return teams.findById(id).orElseThrow(() -> new NotFoundException("no team " + id.value()));
    }

    private Department department(DepartmentId id) {
        return departments.findById(id).orElseThrow(() -> new NotFoundException("no department " + id.value()));
    }

    private DepartmentId departmentOf(ItServiceKey key) {
        return itServices
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no itService " + key.value()))
                .details()
                .department();
    }
}
