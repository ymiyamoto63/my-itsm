package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.contract.domain.RequestTypeIntake;
import com.example.backend.configuration.contract.domain.RequestTypeLink;
import com.example.backend.configuration.servicecatalog.application.ItServices;
import com.example.backend.configuration.servicecatalog.application.ServiceOfferings;
import com.example.backend.configuration.servicecatalog.domain.HelpDesk;
import com.example.backend.configuration.servicecatalog.domain.ItService;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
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
    private final ServiceOfferings offerings;
    private final ApplicationEventPublisher events;

    public RequestTypeServiceBook(
            ProjectAdministration projects,
            RequestTypeServices links,
            ItServices services,
            ServiceOfferings offerings,
            ApplicationEventPublisher events) {
        this.projects = projects;
        this.links = links;
        this.services = services;
        this.offerings = offerings;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Optional<RequestTypeIntake> intakeOf(ProjectKey project, RequestTypeId id) {
        return intakeOf(projects.getRequestType(project, id));
    }

    @AdminOnly
    @Transactional
    public Optional<RequestTypeIntake> assign(
            User actor,
            ProjectKey project,
            RequestTypeId id,
            @Nullable ItServiceId wantedService,
            @Nullable ServiceOptionId wantedOption) {
        RequestType type = projects.getRequestType(project, id);
        Optional<RequestTypeIntake> before = intakeOf(type);
        if (wantedService == null && wantedOption != null) {
            throw new InvalidInputException("an option needs the service it belongs to");
        }
        Optional<RequestTypeIntake> after = Optional.ofNullable(wantedService)
                .map(service -> new RequestTypeIntake(handledBy(project, service), optionOf(service, wantedOption)));
        links.assign(type.id(), wantedService == null ? null : new RequestTypeLink(wantedService, wantedOption));
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange(
                        "service",
                        before.map(RequestTypeIntake::serviceName).orElse(""),
                        after.map(RequestTypeIntake::serviceName).orElse("")),
                new SettingChange(
                        "requiredOption",
                        before.map(RequestTypeIntake::optionName).orElse(""),
                        after.map(RequestTypeIntake::optionName).orElse("")));
        if (!changes.isEmpty()) {
            events.publishEvent(new ProjectSettingChanged(
                    actor, project, ProjectSetting.REQUEST_TYPE_CHANGED, type.name(), changes));
        }
        return after;
    }

    private Optional<RequestTypeIntake> intakeOf(RequestType type) {
        return links.linkOf(type.id())
                .flatMap(link -> services.find(link.service())
                        .map(service -> new RequestTypeIntake(
                                service,
                                offerings.of(link.service()).options().stream()
                                        .filter(option -> option.id().equals(link.option()))
                                        .findFirst()
                                        .orElse(null))));
    }

    private @Nullable ServiceOption optionOf(ItServiceId service, @Nullable ServiceOptionId wanted) {
        if (wanted == null) {
            return null;
        }
        return offerings.of(service).options().stream()
                .filter(option -> option.id().equals(wanted))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException("the option is not one of the service"));
    }

    private ItService handledBy(ProjectKey project, ItServiceId id) {
        ItService service = services.find(id).orElseThrow(() -> new InvalidInputException("no service " + id.value()));
        HelpDesk desk = service.helpDesk();
        if (desk == null || !desk.key().equals(project)) {
            throw new InvalidInputException("the service is not handled by " + project.value());
        }
        return service;
    }
}
