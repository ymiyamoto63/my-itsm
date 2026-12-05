package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.domain.RequestType;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.RequestWebhook;
import com.example.backend.platform.supportdesk.domain.RequestWebhookId;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
import com.example.backend.platform.supportdesk.domain.WebhookRoute;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.SiteLinks;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import com.example.backend.shared.domain.Text;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class WebhookAdministration {

    public static final int MAX_WEBHOOKS = 10;
    static final int NAME_LIMIT = 100;

    private final SupportDesks supportDesks;
    private final RequestTypes requestTypes;
    private final RequestWebhooks webhooks;
    private final ApplicationEventPublisher events;
    private final SiteLinks site;

    public WebhookAdministration(
            SupportDesks supportDesks,
            RequestTypes requestTypes,
            RequestWebhooks webhooks,
            ApplicationEventPublisher events,
            SiteLinks site) {
        this.supportDesks = supportDesks;
        this.requestTypes = requestTypes;
        this.webhooks = webhooks;
        this.events = events;
        this.site = site;
    }

    @Transactional(readOnly = true)
    public List<RequestWebhook> list(SupportDeskKey key) {
        return webhooks.findBySupportDesk(supportDesk(key).id());
    }

    @Transactional
    public IssuedWebhook create(SupportDeskKey key, String name, RequestTypeId requestTypeId, User actor) {
        SupportDesk supportDesk = supportDesk(key);
        String label = Text.required(name, "name", NAME_LIMIT);
        RequestType type = requestTypes
                .find(supportDesk.id(), requestTypeId)
                .orElseThrow(() -> new InvalidInputException(
                        "the request type for the webhook does not belong to this supportDesk"));
        if (webhooks.findBySupportDesk(supportDesk.id()).size() >= MAX_WEBHOOKS) {
            throw new InvalidInputException("a supportDesk has at most " + MAX_WEBHOOKS + " webhooks");
        }
        SecretToken secret = SecretToken.generate();
        RequestWebhook webhook = webhooks.insert(supportDesk.id(), label, type.id(), actor.id(), secret);
        events.publishEvent(new SupportDeskSettingChanged(
                actor,
                key,
                SupportDeskSetting.WEBHOOK_CREATED,
                null,
                List.of(new SettingChange("name", "", label), new SettingChange("requestType", "", type.name()))));
        return new IssuedWebhook(webhook, site.link("api/webhooks/" + secret.value()));
    }

    @Transactional
    public void delete(SupportDeskKey key, RequestWebhookId id, User actor) {
        RequestWebhook deleted = webhooks.delete(supportDesk(key).id(), id)
                .orElseThrow(() -> new NotFoundException("no webhook " + id.value()));
        events.publishEvent(new SupportDeskSettingChanged(
                actor,
                key,
                SupportDeskSetting.WEBHOOK_DELETED,
                null,
                List.of(new SettingChange("name", deleted.name(), ""))));
    }

    @Anyone
    @Transactional
    public Optional<WebhookRoute> receive(SecretToken presented) {
        return webhooks.receive(presented)
                .flatMap(target -> supportDesks
                        .findByKey(target.supportDesk())
                        .flatMap(supportDesk -> requestTypes
                                .find(supportDesk.id(), target.requestType())
                                .map(type ->
                                        new WebhookRoute(target.webhook(), supportDesk, type, target.reporter()))));
    }

    private SupportDesk supportDesk(SupportDeskKey key) {
        return supportDesks.findByKey(key).orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()));
    }
}
