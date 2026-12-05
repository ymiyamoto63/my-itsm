package com.example.backend.integration.notification.application;

import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.integration.notification.domain.CustomerNoticeChanged;
import com.example.backend.integration.notification.domain.CustomerTemplates;
import com.example.backend.integration.notification.domain.NoticeTemplate;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class CustomerNoticeSettings {

    private final SupportDesks supportDesks;
    private final CustomerNoticeTemplates templates;
    private final ApplicationEventPublisher events;

    public CustomerNoticeSettings(
            SupportDesks supportDesks, CustomerNoticeTemplates templates, ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.templates = templates;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public CustomerTemplates of(SupportDeskKey supportDesk) {
        return templates.find(existing(supportDesk));
    }

    @Transactional
    public CustomerTemplates update(
            SupportDeskKey supportDesk, CustomerEvent event, NoticeTemplate template, User actor) {
        NoticeTemplate before = templates.find(existing(supportDesk)).of(event);
        templates.save(supportDesk, event, template.checkedFor(event));
        record(actor, supportDesk, event, false, before, template);
        return templates.find(supportDesk);
    }

    @Transactional
    public CustomerTemplates reset(SupportDeskKey supportDesk, CustomerEvent event, User actor) {
        CustomerTemplates current = templates.find(existing(supportDesk));
        templates.reset(supportDesk, event);
        if (current.isCustomized(event)) {
            record(actor, supportDesk, event, true, current.of(event), event.standard());
        }
        return templates.find(supportDesk);
    }

    private void record(
            User actor,
            SupportDeskKey supportDesk,
            CustomerEvent event,
            boolean reset,
            NoticeTemplate before,
            NoticeTemplate after) {
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange("enabled", String.valueOf(before.enabled()), String.valueOf(after.enabled())),
                new SettingChange("subject", before.subject(), after.subject()),
                new SettingChange("body", before.body(), after.body()));
        if (!changes.isEmpty()) {
            events.publishEvent(new CustomerNoticeChanged(actor, supportDesk, event, reset, changes));
        }
    }

    private SupportDeskKey existing(SupportDeskKey supportDesk) {
        return supportDesks
                .findByKey(supportDesk)
                .map(found -> supportDesk)
                .orElseThrow(() -> new NotFoundException("no supportDesk " + supportDesk.value()));
    }
}
