package com.example.backend.servicedesk.task.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.servicedesk.task.domain.TaskTemplate;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class TaskTemplateBook {

    public static final int MAX_PER_REQUEST_TYPE = 20;

    private final ProjectAdministration projects;
    private final TeamDirectory teams;
    private final TaskTemplates templates;
    private final ApplicationEventPublisher events;

    public TaskTemplateBook(
            ProjectAdministration projects,
            TeamDirectory teams,
            TaskTemplates templates,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.teams = teams;
        this.templates = templates;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<TaskTemplate> templatesOf(ProjectKey project, RequestTypeId type) {
        return templates.findFor(projects.getRequestType(project, type).id());
    }

    @AdminOnly
    @Transactional
    public List<TaskTemplate> save(User actor, ProjectKey project, RequestTypeId id, List<TaskTemplate> wanted) {
        RequestType type = projects.getRequestType(project, id);
        if (wanted.size() > MAX_PER_REQUEST_TYPE) {
            throw new InvalidInputException("a request type has at most " + MAX_PER_REQUEST_TYPE + " tasks");
        }
        String after = described(project, wanted);
        String before = described(project, templates.findFor(type.id()));
        templates.replace(type.id(), wanted);
        List<SettingChange> changes = SettingChange.differences(new SettingChange("tasks", before, after));
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectSettingChanged(
                    actor, project, ProjectSetting.REQUEST_TYPE_CHANGED, type.name(), changes));
        }
        return templates.findFor(type.id());
    }

    private String described(ProjectKey project, List<TaskTemplate> list) {
        return list.stream()
                .map(template -> {
                    TeamId team = template.team();
                    return team == null
                            ? template.title()
                            : template.title() + " ("
                                    + teams.inProject(project, team).name() + ")";
                })
                .collect(Collectors.joining("、"));
    }
}
