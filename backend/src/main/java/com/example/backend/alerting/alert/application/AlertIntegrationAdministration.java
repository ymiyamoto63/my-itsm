package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.shared.application.SiteLinks;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AlertIntegrationAdministration {

    public static final int MAX_INTEGRATIONS = 10;
    static final int NAME_LIMIT = 100;

    private final ItServices itServices;
    private final AlertIntegrations integrations;
    private final ApplicationEventPublisher events;
    private final SiteLinks site;
    private final ItServiceStewards stewards;

    public AlertIntegrationAdministration(
            ItServices itServices,
            AlertIntegrations integrations,
            ApplicationEventPublisher events,
            SiteLinks site,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.integrations = integrations;
        this.events = events;
        this.site = site;
    }

    @Transactional(readOnly = true)
    public List<AlertIntegration> list(ItServiceKey key) {
        return integrations.findByItService(itService(key).id());
    }

    @Transactional
    public IssuedIntegration create(ItServiceKey key, String name, User actor) {
        stewards.check(actor, key);
        ItService itService = itService(key);
        String label = Text.required(name, "name", NAME_LIMIT);
        if (integrations.findByItService(itService.id()).size() >= MAX_INTEGRATIONS) {
            throw new InvalidInputException("a itService has at most " + MAX_INTEGRATIONS + " alert integrations");
        }
        SecretToken secret = SecretToken.generate();
        AlertIntegration integration = integrations.insert(itService.id(), label, secret);
        events.publishEvent(new ItServiceSettingChanged(
                actor,
                key,
                ItServiceSetting.ALERT_INTEGRATION_CREATED,
                null,
                List.of(new SettingChange("name", "", label))));
        return new IssuedIntegration(integration, site.link("api/alert-intake/" + secret.value()));
    }

    @Transactional
    public void delete(ItServiceKey key, AlertIntegrationId id, User actor) {
        stewards.check(actor, key);
        AlertIntegration deleted = integrations
                .delete(itService(key).id(), id)
                .orElseThrow(() -> new NotFoundException("no alert integration " + id.value()));
        events.publishEvent(new ItServiceSettingChanged(
                actor,
                key,
                ItServiceSetting.ALERT_INTEGRATION_DELETED,
                null,
                List.of(new SettingChange("name", deleted.name(), ""))));
    }

    private ItService itService(ItServiceKey key) {
        return itServices.findByKey(key).orElseThrow(() -> new NotFoundException("no itService " + key.value()));
    }
}
