package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.servicecatalog.application.ServiceOfferings;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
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
public class RequestTypeOptionBook {

    private final ItServiceAdministration itServices;
    private final RequestTypeOptions links;
    private final ServiceOfferings offerings;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public RequestTypeOptionBook(
            ItServiceAdministration itServices,
            RequestTypeOptions links,
            ServiceOfferings offerings,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.links = links;
        this.offerings = offerings;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Optional<ServiceOption> optionOf(ItServiceKey itService, RequestTypeId id) {
        RequestType type = itServices.getRequestType(itService, id);
        return links.optionOf(type.id()).map(option -> optionOf(itService, option));
    }

    @StaffOnly
    @Transactional
    public Optional<ServiceOption> assign(
            User actor, ItServiceKey itService, RequestTypeId id, @Nullable ServiceOptionId wanted) {
        stewards.check(actor, itService);
        RequestType type = itServices.getRequestType(itService, id);
        Optional<ServiceOption> before = links.optionOf(type.id()).map(option -> optionOf(itService, option));
        Optional<ServiceOption> after = Optional.ofNullable(wanted).map(option -> optionOf(itService, option));
        links.assign(type.id(), wanted);
        List<SettingChange> changes = SettingChange.differences(new SettingChange(
                "requiredOption",
                before.map(option -> option.draft().name()).orElse(""),
                after.map(option -> option.draft().name()).orElse("")));
        if (!changes.isEmpty()) {
            events.publishEvent(new ItServiceSettingChanged(
                    actor, itService, ItServiceSetting.REQUEST_TYPE_CHANGED, type.name(), changes));
        }
        return after;
    }

    private ServiceOption optionOf(ItServiceKey itService, ServiceOptionId wanted) {
        ItServiceId service = itServices.getItService(itService).id();
        return offerings.of(service).options().stream()
                .filter(option -> option.id().equals(wanted))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException("the option is not one of the service"));
    }
}
