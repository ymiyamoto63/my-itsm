package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.domain.PortalAccess;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class PortalAudienceAdministration {

    private final SupportDeskAdministration supportDesks;
    private final PortalAudiences audiences;
    private final ApplicationEventPublisher events;

    public PortalAudienceAdministration(
            SupportDeskAdministration supportDesks, PortalAudiences audiences, ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.audiences = audiences;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PortalAccess get(SupportDeskKey key) {
        return audiences.find(supportDesks.getSupportDesk(key).id());
    }

    @Transactional
    public PortalAccess update(SupportDeskKey key, PortalAccess access, User actor) {
        SupportDesk supportDesk = supportDesks.getSupportDesk(key);
        PortalAccess before = audiences.find(supportDesk.id());
        if (before != access) {
            audiences.save(supportDesk.id(), access);
            events.publishEvent(new SupportDeskSettingChanged(
                    actor,
                    key,
                    SupportDeskSetting.PORTAL_ACCESS,
                    null,
                    List.of(new SettingChange("portalAccess", before.name(), access.name()))));
        }
        return access;
    }
}
