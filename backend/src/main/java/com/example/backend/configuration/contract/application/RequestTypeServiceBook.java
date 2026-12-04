package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.servicecatalog.application.ItServices;
import com.example.backend.configuration.servicecatalog.domain.HelpDesk;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.ProjectAdministration;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.ProjectSetting;
import com.example.backend.platform.project.domain.ProjectSettingChanged;
import com.example.backend.platform.project.domain.RequestType;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestTypeServiceBook {

    private final ProjectAdministration projects;
    private final RequestTypeServices links;
    private final ItServices services;
    private final ApplicationEventPublisher events;

    public RequestTypeServiceBook(
            ProjectAdministration projects,
            RequestTypeServices links,
            ItServices services,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.links = links;
        this.services = services;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Optional<ItService> serviceOf(ProjectKey project, RequestTypeId id) {
        return links.serviceOf(projects.getRequestType(project, id).id()).flatMap(services::find);
    }

    @AdminOnly
    @Transactional
    public Optional<ItService> assign(User actor, ProjectKey project, RequestTypeId id, @Nullable ItServiceId wanted) {
        RequestType type = projects.getRequestType(project, id);
        Optional<ItService> before = links.serviceOf(type.id()).flatMap(services::find);
        Optional<ItService> after = Optional.ofNullable(wanted).map(service -> handledBy(project, service));
        links.assign(type.id(), wanted);
        List<SettingChange> changes =
                SettingChange.differences(new SettingChange("service", nameOf(before), nameOf(after)));
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectSettingChanged(
                    actor, project, ProjectSetting.REQUEST_TYPE_CHANGED, type.name(), changes));
        }
        return after;
    }

    private ItService handledBy(ProjectKey project, ItServiceId id) {
        ItService service = services.find(id).orElseThrow(() -> new InvalidInputException("no service " + id.value()));
        HelpDesk desk = service.helpDesk();
        if (desk == null || !desk.key().equals(project)) {
            throw new InvalidInputException("the service is not handled by " + project.value());
        }
        return service;
    }

    private static String nameOf(Optional<ItService> service) {
        return service.map(found -> found.draft().name()).orElse("");
    }
}
