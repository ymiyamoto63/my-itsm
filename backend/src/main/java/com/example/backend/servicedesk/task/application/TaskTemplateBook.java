package com.example.backend.servicedesk.task.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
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

    private final SupportDeskAdministration supportDesks;
    private final TeamDirectory teams;
    private final TaskTemplates templates;
    private final ApplicationEventPublisher events;

    public TaskTemplateBook(
            SupportDeskAdministration supportDesks,
            TeamDirectory teams,
            TaskTemplates templates,
            ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.teams = teams;
        this.templates = templates;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<TaskTemplate> templatesOf(SupportDeskKey supportDesk, RequestTypeId type) {
        return templates.findFor(supportDesks.getRequestType(supportDesk, type).id());
    }

    @AdminOnly
    @Transactional
    public List<TaskTemplate> save(
            User actor, SupportDeskKey supportDesk, RequestTypeId id, List<TaskTemplate> wanted) {
        RequestType type = supportDesks.getRequestType(supportDesk, id);
        if (wanted.size() > MAX_PER_REQUEST_TYPE) {
            throw new InvalidInputException("a request type has at most " + MAX_PER_REQUEST_TYPE + " tasks");
        }
        String after = described(supportDesk, wanted);
        String before = described(supportDesk, templates.findFor(type.id()));
        templates.replace(type.id(), wanted);
        List<SettingChange> changes = SettingChange.differences(new SettingChange("tasks", before, after));
        if (!changes.isEmpty()) {
            events.publishEvent(new SupportDeskSettingChanged(
                    actor, supportDesk, SupportDeskSetting.REQUEST_TYPE_CHANGED, type.name(), changes));
        }
        return templates.findFor(type.id());
    }

    private String described(SupportDeskKey supportDesk, List<TaskTemplate> list) {
        return list.stream()
                .map(template -> {
                    TeamId team = template.team();
                    return team == null
                            ? template.title()
                            : template.title() + " ("
                                    + teams.inSupportDesk(supportDesk, team).name() + ")";
                })
                .collect(Collectors.joining("、"));
    }
}
