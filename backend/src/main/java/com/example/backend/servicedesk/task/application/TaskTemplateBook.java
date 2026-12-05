package com.example.backend.servicedesk.task.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.servicedesk.task.domain.TaskTemplate;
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

    private final ItServiceAdministration itServices;
    private final TeamDirectory teams;
    private final TaskTemplates templates;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public TaskTemplateBook(
            ItServiceAdministration itServices,
            TeamDirectory teams,
            TaskTemplates templates,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.teams = teams;
        this.templates = templates;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<TaskTemplate> templatesOf(ItServiceKey itService, RequestTypeId type) {
        return templates.findFor(itServices.getRequestType(itService, type).id());
    }

    @StaffOnly
    @Transactional
    public List<TaskTemplate> save(User actor, ItServiceKey itService, RequestTypeId id, List<TaskTemplate> wanted) {
        stewards.check(actor, itService);
        RequestType type = itServices.getRequestType(itService, id);
        if (wanted.size() > MAX_PER_REQUEST_TYPE) {
            throw new InvalidInputException("a request type has at most " + MAX_PER_REQUEST_TYPE + " tasks");
        }
        String after = described(itService, wanted);
        String before = described(itService, templates.findFor(type.id()));
        templates.replace(type.id(), wanted);
        List<SettingChange> changes = SettingChange.differences(new SettingChange("tasks", before, after));
        if (!changes.isEmpty()) {
            events.publishEvent(new ItServiceSettingChanged(
                    actor, itService, ItServiceSetting.REQUEST_TYPE_CHANGED, type.name(), changes));
        }
        return templates.findFor(type.id());
    }

    private String described(ItServiceKey itService, List<TaskTemplate> list) {
        return list.stream()
                .map(template -> {
                    TeamId team = template.team();
                    return team == null
                            ? template.title()
                            : template.title() + " ("
                                    + teams.inItService(itService, team).name() + ")";
                })
                .collect(Collectors.joining("、"));
    }
}
