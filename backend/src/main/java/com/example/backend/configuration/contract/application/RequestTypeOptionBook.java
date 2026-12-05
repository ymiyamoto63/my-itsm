package com.example.backend.configuration.contract.application;

import com.example.backend.configuration.servicecatalog.application.ServiceOfferings;
import com.example.backend.configuration.servicecatalog.domain.ItServiceId;
import com.example.backend.configuration.servicecatalog.domain.ServiceOption;
import com.example.backend.configuration.servicecatalog.domain.ServiceOptionId;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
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
public class RequestTypeOptionBook {

    private final SupportDeskAdministration supportDesks;
    private final RequestTypeOptions links;
    private final ServiceOfferings offerings;
    private final ApplicationEventPublisher events;

    public RequestTypeOptionBook(
            SupportDeskAdministration supportDesks,
            RequestTypeOptions links,
            ServiceOfferings offerings,
            ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.links = links;
        this.offerings = offerings;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public Optional<ServiceOption> optionOf(SupportDeskKey supportDesk, RequestTypeId id) {
        RequestType type = supportDesks.getRequestType(supportDesk, id);
        return links.optionOf(type.id()).map(option -> optionOf(supportDesk, option));
    }

    @AdminOnly
    @Transactional
    public Optional<ServiceOption> assign(
            User actor, SupportDeskKey supportDesk, RequestTypeId id, @Nullable ServiceOptionId wanted) {
        RequestType type = supportDesks.getRequestType(supportDesk, id);
        Optional<ServiceOption> before = links.optionOf(type.id()).map(option -> optionOf(supportDesk, option));
        Optional<ServiceOption> after = Optional.ofNullable(wanted).map(option -> optionOf(supportDesk, option));
        links.assign(type.id(), wanted);
        List<SettingChange> changes = SettingChange.differences(new SettingChange(
                "requiredOption",
                before.map(option -> option.draft().name()).orElse(""),
                after.map(option -> option.draft().name()).orElse("")));
        if (!changes.isEmpty()) {
            events.publishEvent(new SupportDeskSettingChanged(
                    actor, supportDesk, SupportDeskSetting.REQUEST_TYPE_CHANGED, type.name(), changes));
        }
        return after;
    }

    private ServiceOption optionOf(SupportDeskKey supportDesk, ServiceOptionId wanted) {
        ItServiceId service =
                new ItServiceId(supportDesks.getSupportDesk(supportDesk).id().value());
        return offerings.of(service).options().stream()
                .filter(option -> option.id().equals(wanted))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException("the option is not one of the service"));
    }
}
