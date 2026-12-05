package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.SecretToken;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.platform.itservice.domain.RequestType;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.platform.itservice.domain.RequestWebhook;
import com.example.backend.platform.itservice.domain.RequestWebhookId;
import com.example.backend.platform.itservice.domain.WebhookRoute;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.application.SiteLinks;
import com.example.backend.shared.application.StaffOnly;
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
@StaffOnly
public class WebhookAdministration {

    public static final int MAX_WEBHOOKS = 10;
    static final int NAME_LIMIT = 100;

    private final ItServices itServices;
    private final RequestTypes requestTypes;
    private final RequestWebhooks webhooks;
    private final ApplicationEventPublisher events;
    private final SiteLinks site;
    private final ItServiceStewards stewards;

    public WebhookAdministration(
            ItServices itServices,
            RequestTypes requestTypes,
            RequestWebhooks webhooks,
            ApplicationEventPublisher events,
            SiteLinks site,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.requestTypes = requestTypes;
        this.webhooks = webhooks;
        this.events = events;
        this.site = site;
    }

    @Transactional(readOnly = true)
    public List<RequestWebhook> list(ItServiceKey key) {
        return webhooks.findByItService(itService(key).id());
    }

    @Transactional
    public IssuedWebhook create(ItServiceKey key, String name, RequestTypeId requestTypeId, User actor) {
        stewards.check(actor, key);
        ItService itService = itService(key);
        String label = Text.required(name, "name", NAME_LIMIT);
        RequestType type = requestTypes
                .find(itService.id(), requestTypeId)
                .orElseThrow(() -> new InvalidInputException(
                        "the request type for the webhook does not belong to this itService"));
        if (webhooks.findByItService(itService.id()).size() >= MAX_WEBHOOKS) {
            throw new InvalidInputException("a itService has at most " + MAX_WEBHOOKS + " webhooks");
        }
        SecretToken secret = SecretToken.generate();
        RequestWebhook webhook = webhooks.insert(itService.id(), label, type.id(), actor.id(), secret);
        events.publishEvent(new ItServiceSettingChanged(
                actor,
                key,
                ItServiceSetting.WEBHOOK_CREATED,
                null,
                List.of(new SettingChange("name", "", label), new SettingChange("requestType", "", type.name()))));
        return new IssuedWebhook(webhook, site.link("api/webhooks/" + secret.value()));
    }

    @Transactional
    public void delete(ItServiceKey key, RequestWebhookId id, User actor) {
        stewards.check(actor, key);
        RequestWebhook deleted = webhooks.delete(itService(key).id(), id)
                .orElseThrow(() -> new NotFoundException("no webhook " + id.value()));
        events.publishEvent(new ItServiceSettingChanged(
                actor,
                key,
                ItServiceSetting.WEBHOOK_DELETED,
                null,
                List.of(new SettingChange("name", deleted.name(), ""))));
    }

    @Anyone
    @Transactional
    public Optional<WebhookRoute> receive(SecretToken presented) {
        return webhooks.receive(presented)
                .flatMap(target -> itServices
                        .findByKey(target.itService())
                        .flatMap(itService -> requestTypes
                                .find(itService.id(), target.requestType())
                                .map(type -> new WebhookRoute(target.webhook(), itService, type, target.reporter()))));
    }

    private ItService itService(ItServiceKey key) {
        return itServices.findByKey(key).orElseThrow(() -> new NotFoundException("no itService " + key.value()));
    }
}
