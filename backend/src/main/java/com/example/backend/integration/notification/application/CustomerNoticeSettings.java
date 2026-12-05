package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerNoticeChanged;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceStewards;
import com.example.backend.platform.itservice.application.ItServices;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CustomerNoticeSettings {

    private final ItServices itServices;
    private final CustomerNoticeTemplates templates;
    private final ApplicationEventPublisher events;
    private final ItServiceStewards stewards;

    public CustomerNoticeSettings(
            ItServices itServices,
            CustomerNoticeTemplates templates,
            ApplicationEventPublisher events,
            ItServiceStewards stewards) {
        this.stewards = stewards;
        this.itServices = itServices;
        this.templates = templates;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public CustomerTemplates of(ItServiceKey itService) {
        return templates.find(existing(itService));
    }

    @Transactional
    public CustomerTemplates update(ItServiceKey itService, CustomerEvent event, NoticeTemplate template, User actor) {
        stewards.check(actor, itService);
        NoticeTemplate before = templates.find(existing(itService)).of(event);
        templates.save(itService, event, template.checkedFor(event));
        record(actor, itService, event, false, before, template);
        return templates.find(itService);
    }

    @Transactional
    public CustomerTemplates reset(ItServiceKey itService, CustomerEvent event, User actor) {
        stewards.check(actor, itService);
        CustomerTemplates current = templates.find(existing(itService));
        templates.reset(itService, event);
        if (current.isCustomized(event)) {
            record(actor, itService, event, true, current.of(event), event.standard());
        }
        return templates.find(itService);
    }

    private void record(
            User actor,
            ItServiceKey itService,
            CustomerEvent event,
            boolean reset,
            NoticeTemplate before,
            NoticeTemplate after) {
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("enabled", String.valueOf(before.enabled()), String.valueOf(after.enabled())),
                new SettingChange("subject", before.subject(), after.subject()),
                new SettingChange("body", before.body(), after.body()));
        if (!changes.isEmpty()) {
            events.publishEvent(new CustomerNoticeChanged(actor, itService, event, reset, changes));
        }
    }

    private ItServiceKey existing(ItServiceKey itService) {
        return itServices
                .findByKey(itService)
                .map(found -> itService)
                .orElseThrow(() -> new NotFoundException("no itService " + itService.value()));
    }
}
