package com.example.backend.alerting.alert.application;

import com.example.backend.alerting.alert.domain.AlertIntegration;
import com.example.backend.alerting.alert.domain.AlertIntegrationId;
import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.SiteLinks;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class AlertIntegrationAdministration {

    public static final int MAX_INTEGRATIONS = 10;
    static final int NAME_LIMIT = 100;

    private final SupportDesks supportDesks;
    private final AlertIntegrations integrations;
    private final ApplicationEventPublisher events;
    private final SiteLinks site;

    public AlertIntegrationAdministration(
            SupportDesks supportDesks,
            AlertIntegrations integrations,
            ApplicationEventPublisher events,
            SiteLinks site) {
        this.supportDesks = supportDesks;
        this.integrations = integrations;
        this.events = events;
        this.site = site;
    }

    @Transactional(readOnly = true)
    public List<AlertIntegration> list(SupportDeskKey key) {
        return integrations.findBySupportDesk(supportDesk(key).id());
    }

    @Transactional
    public IssuedIntegration create(SupportDeskKey key, String name, User actor) {
        SupportDesk supportDesk = supportDesk(key);
        String label = Text.required(name, "name", NAME_LIMIT);
        if (integrations.findBySupportDesk(supportDesk.id()).size() >= MAX_INTEGRATIONS) {
            throw new InvalidInputException("a supportDesk has at most " + MAX_INTEGRATIONS + " alert integrations");
        }
        SecretToken secret = SecretToken.generate();
        AlertIntegration integration = integrations.insert(supportDesk.id(), label, secret);
        events.publishEvent(new SupportDeskSettingChanged(
                actor,
                key,
                SupportDeskSetting.ALERT_INTEGRATION_CREATED,
                null,
                List.of(new SettingChange("name", "", label))));
        return new IssuedIntegration(integration, site.link("api/alert-intake/" + secret.value()));
    }

    @Transactional
    public void delete(SupportDeskKey key, AlertIntegrationId id, User actor) {
        AlertIntegration deleted = integrations
                .delete(supportDesk(key).id(), id)
                .orElseThrow(() -> new NotFoundException("no alert integration " + id.value()));
        events.publishEvent(new SupportDeskSettingChanged(
                actor,
                key,
                SupportDeskSetting.ALERT_INTEGRATION_DELETED,
                null,
                List.of(new SettingChange("name", deleted.name(), ""))));
    }

    private SupportDesk supportDesk(SupportDeskKey key) {
        return supportDesks.findByKey(key).orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()));
    }
}
