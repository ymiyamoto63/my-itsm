package com.example.backend.platform.project.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.project.domain.ProjectAgentMembers;
import com.example.backend.platform.project.domain.ProjectAgents;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.ServiceProject;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class ProjectAgentAdministration {

    private final ProjectAdministration projects;
    private final ProjectAgentLists lists;
    private final Users users;
    private final ApplicationEventPublisher events;

    public ProjectAgentAdministration(
            ProjectAdministration projects, ProjectAgentLists lists, Users users, ApplicationEventPublisher events) {
        this.projects = projects;
        this.lists = lists;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public ProjectAgentMembers get(ProjectKey key) {
        return members(lists.find(projects.getProject(key).id()));
    }

    @Transactional
    public ProjectAgentMembers update(ProjectKey key, ProjectAgents agents, User actor) {
        ServiceProject project = projects.getProject(key);
        ProjectAgentMembers before = members(lists.find(project.id()));
        ProjectAgentMembers after = members(agents);
        lists.save(project.id(), agents);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange(
                        "agentAccess", before.access().name(), after.access().name()),
                new SettingChange("projectAgents", names(before), names(after)));
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectSettingChanged(actor, key, ProjectSetting.AGENTS, null, changes));
        }
        return after;
    }

    private ProjectAgentMembers members(ProjectAgents agents) {
        return new ProjectAgentMembers(
                agents.access(),
                agents.agents().stream()
                        .map(this::agent)
                        .sorted(Comparator.comparing(User::displayName))
                        .toList());
    }

    private User agent(UserId id) {
        return users.findById(id)
                .filter(user -> user.role() == Role.AGENT)
                .orElseThrow(() -> new InvalidInputException(id.value() + " must be an agent"));
    }

    private static String names(ProjectAgentMembers members) {
        return members.agents().stream().map(User::displayName).collect(Collectors.joining("、"));
    }
}
